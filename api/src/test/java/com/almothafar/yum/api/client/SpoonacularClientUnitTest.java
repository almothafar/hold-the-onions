package com.almothafar.yum.api.client;

import com.almothafar.yum.api.client.SpoonacularClient.RecipePage;
import com.almothafar.yum.api.common.SpringJsonMapper;
import com.almothafar.yum.api.common.TestRecipeCache;
import com.almothafar.yum.api.common.TestSpoonacular;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.MealType;
import com.almothafar.yum.api.model.SearchParams;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestMatcher;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.almothafar.yum.api.common.RecipeTestData.spoonacularPage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Named.named;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParamCount;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParamList;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

// Spoonacular is replaced on the client's own RestClient, so the tests see the URL the client sends.
class SpoonacularClientUnitTest {

    private static final String TRIVIA = "{\"text\": \"Honey never spoils.\"}";
    // Late on one of Spoonacular's days, which end at midnight UTC.
    private static final Instant LATE = Instant.parse("2026-11-27T23:59:00Z");

    // The time that says which of Spoonacular's days it is: it stands still unless a test moves it.
    private Instant now = LATE;

    private MockRestServiceServer spoonacular;

    private SpoonacularClient client;

    private static Stream<Arguments> searchRecipesPagesProvider() {
        return Stream.of(
                Arguments.of(1, 12, 0),
                Arguments.of(2, 12, 12),
                Arguments.of(3, 10, 20),
                Arguments.of(76, 12, 900) // the last page Spoonacular can reach at 12 per page
        );
    }

    private static Stream<Arguments> lastReachablePageNoProvider() {
        return Stream.of(
                Arguments.of(12, 76),
                Arguments.of(10, 91),
                Arguments.of(50, 19)
        );
    }

    // What Spoonacular does, and the status and reason a client gets for it. The two timeouts are how the JDK client and the others report one.
    private static Stream<Arguments> spoonacularFailuresProvider() {
        return Stream.of(
                Arguments.of(named("401 Unauthorized", withUnauthorizedRequest()), HttpStatus.BAD_GATEWAY, "Spoonacular rejected the api's key"),
                Arguments.of(named("402 Payment Required", withStatus(HttpStatus.PAYMENT_REQUIRED)), HttpStatus.SERVICE_UNAVAILABLE,
                        "Spoonacular's daily quota is used up; it resets at midnight UTC"),
                Arguments.of(named("429 Too Many Requests", withTooManyRequests()), HttpStatus.TOO_MANY_REQUESTS,
                        "Spoonacular is getting more requests than it allows; try again in a minute"),
                Arguments.of(named("500 Internal Server Error", withServerError()), HttpStatus.BAD_GATEWAY, "Spoonacular answered 500"),
                Arguments.of(named("the JDK client's timeout", withException(new HttpTimeoutException("request timed out"))), HttpStatus.GATEWAY_TIMEOUT,
                        "Spoonacular didn't answer in time"),
                Arguments.of(named("a socket timeout", withException(new SocketTimeoutException("Read timed out"))), HttpStatus.GATEWAY_TIMEOUT,
                        "Spoonacular didn't answer in time"),
                Arguments.of(named("a refused connection", withException(new ConnectException("Connection refused"))), HttpStatus.BAD_GATEWAY,
                        "Couldn't reach Spoonacular")
        );
    }

    // Spoonacular's error answers don't say what they cost, in X-API-Quota-Request: they cost nothing.
    private static Stream<Named<ResponseCreator>> unchargedFailuresProvider() {
        return Stream.of(
                named("401 Unauthorized", withUnauthorizedRequest()),
                named("402 Payment Required", withStatus(HttpStatus.PAYMENT_REQUIRED)),
                named("429 Too Many Requests", withTooManyRequests()),
                named("500 Internal Server Error", withServerError())
        );
    }

    // A recipe as Spoonacular sends it with its nutrition, cut down to a few of its fields; "vegan" stands for the many the api doesn't read.
    private static String spoonacularRecipe(int id, String title) {
        return """
                {"id": %d, "title": "%s", "image": "https://img.spoonacular.com/recipes/%d-556x370.jpg", "servings": 2, "readyInMinutes": 45,
                 "spoonacularScore": 87.5, "pricePerServing": 163.15, "glutenFree": true, "vegan": false,
                 "sourceName": "Foodista", "sourceUrl": "https://www.foodista.com/recipe/%d",
                 "nutrition": {
                   "nutrients": [{"name": "Calories", "amount": 584.46, "unit": "kcal", "percentOfDailyNeeds": 29.22}],
                   "ingredients": [{"id": 20081, "name": "flour", "amount": 0.5, "unit": "cups", "nutrients": [{"name": "Calories", "amount": 227.5, "unit": "kcal"}]}]
                 }}
                """.formatted(id, title, id, id);
    }

    // An answer Spoonacular charged for, which says how many points of the day's quota are left.
    private static ResponseCreator chargedAnswer(String body, String quotaLeft) {
        return withSuccess(body, APPLICATION_JSON).header("X-API-Quota-Left", quotaLeft);
    }

    private static RequestMatcher noQueryParam(String name) {
        return request -> assertThat(UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams()).doesNotContainKey(name);
    }

    // With the recipe cache switched off, every call reaches the stand-in Spoonacular; WithTheRecipeCacheSwitchedOn switches it on.
    @BeforeEach
    void setup() {
        connect(TestRecipeCache.off());
    }

    private void connect(RecipeCache recipeCache) {
        final TestSpoonacular standIn = TestSpoonacular.connect(() -> now, recipeCache);
        spoonacular = standIn.server();
        client = standIn.client();
    }

    @AfterEach
    void verifySpoonacularRequests() {
        spoonacular.verify();
    }

    @ParameterizedTest
    @MethodSource("searchRecipesPagesProvider")
    void searchRecipesSkipsTheResultsOfThePagesBefore(int pageNo, int pageSize, int offset) {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("offset", String.valueOf(offset)))
                .andExpect(queryParam("number", String.valueOf(pageSize)))
                .andRespond(withSuccess(spoonacularPage(offset, pageSize, 1000), APPLICATION_JSON));

        final RecipePage page = client.searchRecipes(new SearchParams("honey"), pageNo, pageSize);

        assertThat(page.pageNo()).isEqualTo(pageNo);
        assertThat(page.pageSize()).isEqualTo(pageSize);
        assertThat(page.total()).isEqualTo(1000);
    }

    // Spoonacular skips at most 900 results.
    @ParameterizedTest
    @MethodSource("lastReachablePageNoProvider")
    void lastReachablePageNoIsTheLastPageSpoonacularCanSkipTo(int pageSize, int lastPageNo) {
        assertThat(client.lastReachablePageNo(pageSize)).isEqualTo(lastPageNo);
    }

    // Values are read from the URL as sent, so a space shows as %20, and a list goes out in one order.
    @Test
    void searchRecipesSendsTheQueryAndEachSearchOptionOnceUnderSpoonacularsNames() {
        final SearchParams params = new SearchParams("honey")
                .setSortBy("calories")
                .setSortOrder("asc")
                .setIncludeIngredients(new LinkedHashSet<>(List.of("egg", "brown sugar")))
                .setExcludeIngredients(Set.of("nuts"))
                .setMinCalories(100)
                .setMaxCalories(500)
                .setMealType(MealType.MAIN_COURSE);

        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(queryParamList("query", contains("honey")))
                .andExpect(queryParamList("sort", contains("calories")))
                .andExpect(queryParamList("sortDirection", contains("asc")))
                .andExpect(queryParamList("includeIngredients", contains("brown%20sugar,egg")))
                .andExpect(queryParamList("excludeIngredients", contains("nuts")))
                .andExpect(queryParamList("minCalories", contains("100")))
                .andExpect(queryParamList("maxCalories", contains("500")))
                .andExpect(queryParamList("type", contains("main%20course")))
                // The ones above, plus offset, number and addRecipeNutrition.
                .andExpect(queryParamCount(11))
                .andRespond(withSuccess(spoonacularPage(0, 12, 1), APPLICATION_JSON));

        client.searchRecipes(params, 1, 12);
    }

    // A brace is the user's text, not a URI template variable, so it is sent encoded.
    @Test
    void searchRecipesSendsABraceInTheQueryOrAnIngredientAsText() {
        final SearchParams params = new SearchParams("{x}").setIncludeIngredients(new LinkedHashSet<>(List.of("{y}", "egg")));

        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(queryParamList("query", contains("%7Bx%7D")))
                .andExpect(queryParamList("includeIngredients", contains("egg,%7By%7D")))
                .andRespond(withSuccess(spoonacularPage(0, 12, 0), APPLICATION_JSON));

        client.searchRecipes(params, 1, 12);
    }

    @Test
    void searchRecipesLeavesOutAnEmptyIngredientList() {
        final SearchParams params = new SearchParams("honey").setIncludeIngredients(Set.of()).setExcludeIngredients(Set.of("nuts"));

        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(noQueryParam("includeIngredients"))
                .andExpect(queryParamList("excludeIngredients", contains("nuts")))
                .andRespond(withSuccess(spoonacularPage(0, 12, 1), APPLICATION_JSON));

        client.searchRecipes(params, 1, 12);
    }

    // Spoonacular answers "Chicken Curry" as it answers "chicken curry", so the two go out as one request, which the recipe cache answers alike.
    @Test
    void searchRecipesSendsTheTextInLowerCaseWithSingleSpaces() {
        final SearchParams params = new SearchParams("  Chicken \t Curry ").setSortBy("Calories").setSortOrder("ASC");

        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(queryParamList("query", contains("chicken%20curry")))
                .andExpect(queryParamList("sort", contains("calories")))
                .andExpect(queryParamList("sortDirection", contains("asc")))
                .andRespond(withSuccess(spoonacularPage(0, 12, 0), APPLICATION_JSON));

        client.searchRecipes(params, 1, 12);
    }

    // Spoonacular answers ingredients in any order alike, so they go out sorted, in lower case and once each.
    @Test
    void searchRecipesSendsTheIngredientsInOneOrderWhateverOrderTheyCameIn() {
        final SearchParams params = new SearchParams("curry")
                .setIncludeIngredients(new LinkedHashSet<>(List.of("Rice", "onion", "rice")))
                .setExcludeIngredients(new LinkedHashSet<>(List.of("nuts", " Brown  Sugar")));

        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(queryParamList("includeIngredients", contains("onion,rice")))
                .andExpect(queryParamList("excludeIngredients", contains("brown%20sugar,nuts")))
                .andRespond(withSuccess(spoonacularPage(0, 12, 0), APPLICATION_JSON));

        client.searchRecipes(params, 1, 12);
    }

    @Test
    void searchRecipesSendsTheKeyAndReadsTheRecipesWithTheirNutrition() {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(header("x-api-key", "MOCK-API-KEY"))
                .andExpect(queryParamList("addRecipeNutrition", contains("true")))
                .andRespond(withSuccess("""
                        {"results": [%s, %s], "offset": 12, "number": 12, "totalResults": 14}
                        """.formatted(spoonacularRecipe(1, "First Recipe"), spoonacularRecipe(2, "Second Recipe")), APPLICATION_JSON));

        final RecipePage page = client.searchRecipes(new SearchParams("pasta"), 2, 12);

        assertThat(page.recipes())
                .extracting(RecipeDetailsDTO::getId, RecipeDetailsDTO::getTitle)
                .containsExactly(tuple(1, "First Recipe"), tuple(2, "Second Recipe"));
        assertThat(page.recipes().getFirst().getCalories()).isEqualByComparingTo("584.46");
        assertThat(page.pageNo()).isEqualTo(2);
        assertThat(page.pageSize()).isEqualTo(12);
        assertThat(page.total()).isEqualTo(14);
    }

    // The status the search page tells a used-up quota by. randomJokeAnswersSpoonacularsFailureWithAStatusOfOurs goes through each of Spoonacular's failures.
    @Test
    void searchRecipesAnswersAUsedUpQuotaWithServiceUnavailable() {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch")))
                .andRespond(withStatus(HttpStatus.PAYMENT_REQUIRED).contentType(APPLICATION_JSON).body("""
                        {"status": "failure", "code": 402, "message": "Your daily points limit of 150 has been reached."}
                        """));

        assertThatThrownBy(() -> client.searchRecipes(new SearchParams("honey"), 1, 12))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", "Spoonacular's daily quota is used up; it resets at midnight UTC")
                .hasFieldOrPropertyWithValue("status", HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void recipeDetailsAsksForTheRecipeWithItsNutritionAndWithoutWinePairing() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/recipes/716429/information?includeNutrition=true&addWinePairing=false"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-api-key", "MOCK-API-KEY"))
                .andRespond(withSuccess(spoonacularRecipe(716429, "Pasta with Garlic"), APPLICATION_JSON));

        final RecipeDetailsDTO recipe = client.recipeDetails(716429);

        assertThat(recipe.getId()).isEqualTo(716429);
        assertThat(recipe.getTitle()).isEqualTo("Pasta with Garlic");
        assertThat(recipe.getServings()).isEqualTo(2);
        assertThat(recipe.getGlutenFree()).isTrue();
        // Spoonacular's names: spoonacularScore and pricePerServing.
        assertThat(recipe.getRating()).isEqualByComparingTo("87.5");
        assertThat(recipe.getPrice()).isEqualByComparingTo("163.15");
        assertThat(recipe.getCalories()).isEqualByComparingTo("584.46");
        assertThat(recipe.getCalculatedCalories()).isEqualByComparingTo("227.5");
        assertThat(recipe.getSourceName()).isEqualTo("Foodista");
        assertThat(recipe.getSourceUrl()).isEqualTo("https://www.foodista.com/recipe/716429");
    }

    @Test
    void recipeDetailsAnswersNotFoundForAnIdSpoonacularDoesNotKnow() {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/999999999/information")))
                .andRespond(withResourceNotFound().contentType(APPLICATION_JSON).body("""
                        {"status": "failure", "code": 404, "message": "A recipe with the id 999999999 does not exist."}
                        """));

        assertThatThrownBy(() -> client.recipeDetails(999999999))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", "There is no recipe with the id 999999999")
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);
    }

    @Test
    void randomJokeSendsTheKeyAndAnswersTheJokeText() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-api-key", "MOCK-API-KEY"))
                .andRespond(withSuccess("""
                        {"text": "Any salad can be a Caesar salad if you stab it enough."}
                        """, APPLICATION_JSON));

        assertThat(client.randomJoke()).contains("Any salad can be a Caesar salad if you stab it enough.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"text\": null}"})
    void randomJokeIsEmptyWhenTheAnswerHasNoText(String answer) {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random")).andRespond(withSuccess(answer, APPLICATION_JSON));

        assertThat(client.randomJoke()).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("spoonacularFailuresProvider")
    void randomJokeAnswersSpoonacularsFailureWithAStatusOfOurs(ResponseCreator failure, HttpStatus status, String reason) {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random")).andRespond(failure);

        assertThatThrownBy(() -> client.randomJoke())
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", reason)
                .hasFieldOrPropertyWithValue("status", status);
    }

    @ParameterizedTest
    @MethodSource("unchargedFailuresProvider")
    void randomTriviaAnswersAnErrorWithoutAQuotaHeaderAsUncharged(ResponseCreator failure) {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(failure);

        assertThatThrownBy(() -> client.randomTrivia()).isInstanceOf(UnchargedSpoonacularFailureException.class);
    }

    // An error answer that says what it cost was charged for.
    @Test
    void randomTriviaAnswersAnErrorWithAQuotaHeaderAsCharged() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(withServerError().header("X-API-Quota-Request", "1.0"));

        assertThatThrownBy(() -> client.randomTrivia())
                .isInstanceOf(ResponseStatusException.class)
                .isNotInstanceOf(UnchargedSpoonacularFailureException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_GATEWAY);
    }

    // Without an answer there is no telling what Spoonacular charged.
    @Test
    void randomTriviaAnswersATimeoutAsCharged() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random"))
                .andRespond(withException(new HttpTimeoutException("request timed out")));

        assertThatThrownBy(() -> client.randomTrivia())
                .isInstanceOf(ResponseStatusException.class)
                .isNotInstanceOf(UnchargedSpoonacularFailureException.class);
    }

    @Test
    void randomTriviaSendsTheKeyAndAnswersTheTriviaText() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-api-key", "MOCK-API-KEY"))
                .andRespond(withSuccess("""
                        {"text": "Honey never spoils."}
                        """, APPLICATION_JSON));

        assertThat(client.randomTrivia()).contains("Honey never spoils.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"text\": null}"})
    void randomTriviaIsEmptyWhenTheAnswerHasNoText(String answer) {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(withSuccess(answer, APPLICATION_JSON));

        assertThat(client.randomTrivia()).isEmpty();
    }

    @Test
    void quotaLeftTodayIsUnknownBeforeAnyAnswer() {
        assertThat(client.quotaLeftToday()).isEmpty();
    }

    // X-API-Quota-Left as Spoonacular may write it: below zero too, when a call cost more than was left.
    @ParameterizedTest
    @ValueSource(strings = {"133.68", "20", "0", "-0.5"})
    void quotaLeftTodayIsWhatTheAnswerSaid(String points) {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(chargedAnswer(TRIVIA, points));

        client.randomTrivia();

        assertThat(client.quotaLeftToday()).hasValueSatisfying(left -> assertThat(left).isEqualByComparingTo(points));
    }

    // Searches spend the quota too, so the latest answer to any call says what is left.
    @Test
    void quotaLeftTodayIsWhatTheLatestAnswerSaid() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(chargedAnswer(TRIVIA, "133.68"));
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andRespond(chargedAnswer(spoonacularPage(0, 12, 0), "131.96"));

        client.randomTrivia();
        client.searchRecipes(new SearchParams("pasta"), 1, 12);

        assertThat(client.quotaLeftToday()).hasValueSatisfying(left -> assertThat(left).isEqualByComparingTo("131.96"));
    }

    // Spoonacular's error answers cost nothing and say nothing about the quota, so what the answer before said still holds.
    @Test
    void quotaLeftTodayStaysWhatItWasAfterAnErrorAnswer() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(chargedAnswer(TRIVIA, "133.68"));
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(withServerError());

        client.randomTrivia();
        assertThatThrownBy(() -> client.randomTrivia()).isInstanceOf(UnchargedSpoonacularFailureException.class);

        assertThat(client.quotaLeftToday()).hasValueSatisfying(left -> assertThat(left).isEqualByComparingTo("133.68"));
    }

    // The quota resets at midnight UTC: a minute before, yesterday's answer still holds; from midnight, nothing is known until the next answer.
    @Test
    void quotaLeftTodayIsUnknownFromMidnightUtc() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(chargedAnswer(TRIVIA, "3.5"));

        client.randomTrivia();
        now = LATE.plus(Duration.ofSeconds(59));
        assertThat(client.quotaLeftToday()).isPresent();
        now = LATE.plus(Duration.ofMinutes(1));
        assertThat(client.quotaLeftToday()).isEmpty();
    }

    // An answer to a call sent before midnight UTC that comes back after it may speak for the day that ended, so the new day starts unknown.
    @Test
    void quotaLeftTodayIsUnknownAfterAnAnswerThatCrossedMidnightUtc() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(request -> {
            now = LATE.plus(Duration.ofMinutes(1));
            return chargedAnswer(TRIVIA, "3.5").createResponse(request);
        });

        client.randomTrivia();

        assertThat(client.quotaLeftToday()).isEmpty();
    }

    // A value that isn't a number of points is left out, and the call still answers.
    @Test
    void quotaLeftTodayIgnoresAQuotaHeaderThatIsNotANumber() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(chargedAnswer(TRIVIA, "plenty"));

        assertThat(client.randomTrivia()).contains("Honey never spoils.");
        assertThat(client.quotaLeftToday()).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void theClientIsNotCreatedWithoutAKey(String apiKey) {
        assertThatThrownBy(() -> new SpoonacularClient(RestClient.builder(), apiKey, SpringJsonMapper.get(), () -> now, TestRecipeCache.off()))
                .isInstanceOf(MissingSpoonacularKeyException.class)
                .hasMessage("SPOONACULAR_API_KEY is not set: the api needs a Spoonacular key");
    }

    // The stand-in Spoonacular expects each request once, so a second call that reached it would fail the test.
    @Nested
    class WithTheRecipeCacheSwitchedOn {

        @BeforeEach
        void switchTheRecipeCacheOn() {
            connect(TestRecipeCache.on());
        }

        // Each call reads the answer into recipes of its own, so changing one caller's recipes doesn't change the next caller's.
        @Test
        void searchRecipesAsksSpoonacularOnceForTheSameSearch() {
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                    .andRespond(withSuccess("""
                            {"results": [%s], "offset": 0, "number": 12, "totalResults": 1}
                            """.formatted(spoonacularRecipe(1, "First Recipe")), APPLICATION_JSON));

            final RecipePage first = client.searchRecipes(new SearchParams("honey"), 1, 12);
            final RecipePage again = client.searchRecipes(new SearchParams("honey"), 1, 12);

            assertThat(again).usingRecursiveComparison().isEqualTo(first);
            assertThat(again.recipes().getFirst()).isNotSameAs(first.recipes().getFirst());
        }

        @Test
        void searchRecipesAsksSpoonacularOnceForTheSameSearchInAnotherCaseSpacingOrOrder() {
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                    .andRespond(withSuccess(spoonacularPage(0, 12, 14), APPLICATION_JSON));

            final SearchParams typed = new SearchParams("Chicken Curry").setIncludeIngredients(new LinkedHashSet<>(List.of("rice", "onion")));
            final SearchParams retyped = new SearchParams("chicken  curry").setIncludeIngredients(new LinkedHashSet<>(List.of("Onion", "rice")));

            assertThat(client.searchRecipes(typed, 1, 12).total()).isEqualTo(14);
            assertThat(client.searchRecipes(retyped, 1, 12).total()).isEqualTo(14);
        }

        @Test
        void searchRecipesAsksSpoonacularAgainForAnotherPage() {
            spoonacular.expect(queryParam("offset", "0")).andRespond(withSuccess(spoonacularPage(0, 12, 30), APPLICATION_JSON));
            spoonacular.expect(queryParam("offset", "12")).andRespond(withSuccess(spoonacularPage(12, 12, 30), APPLICATION_JSON));

            assertThat(client.searchRecipes(new SearchParams("honey"), 1, 12).pageNo()).isEqualTo(1);
            assertThat(client.searchRecipes(new SearchParams("honey"), 2, 12).pageNo()).isEqualTo(2);
        }

        @Test
        void searchRecipesAsksSpoonacularAgainForAnotherQuery() {
            spoonacular.expect(queryParam("query", "honey")).andRespond(withSuccess(spoonacularPage(0, 12, 14), APPLICATION_JSON));
            spoonacular.expect(queryParam("query", "pasta")).andRespond(withSuccess(spoonacularPage(0, 12, 30), APPLICATION_JSON));

            assertThat(client.searchRecipes(new SearchParams("honey"), 1, 12).total()).isEqualTo(14);
            assertThat(client.searchRecipes(new SearchParams("pasta"), 1, 12).total()).isEqualTo(30);
        }

        @Test
        void searchRecipesAsksSpoonacularAgainAfterAFailure() {
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?"))).andRespond(withServerError());
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                    .andRespond(withSuccess(spoonacularPage(0, 12, 14), APPLICATION_JSON));

            assertThatThrownBy(() -> client.searchRecipes(new SearchParams("honey"), 1, 12))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_GATEWAY);
            assertThat(client.searchRecipes(new SearchParams("honey"), 1, 12).total()).isEqualTo(14);
        }

        // Kept, an answer the client can't read would fail every caller, until its time is up, without asking Spoonacular again.
        @Test
        void searchRecipesAsksSpoonacularAgainAfterAnAnswerItCannotRead() {
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                    .andRespond(withSuccess("<html>Down for maintenance</html>", APPLICATION_JSON));
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                    .andRespond(withSuccess(spoonacularPage(0, 12, 14), APPLICATION_JSON));

            assertThatThrownBy(() -> client.searchRecipes(new SearchParams("honey"), 1, 12)).isInstanceOf(JacksonException.class);
            assertThat(client.searchRecipes(new SearchParams("honey"), 1, 12).total()).isEqualTo(14);
        }

        @Test
        void recipeDetailsAsksSpoonacularAgainAfterAnAnswerWithoutABody() {
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/1/information?"))).andRespond(withSuccess());
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/1/information?")))
                    .andRespond(withSuccess(spoonacularRecipe(1, "First Recipe"), APPLICATION_JSON));

            assertThatThrownBy(() -> client.recipeDetails(1))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasFieldOrPropertyWithValue("reason", "Failed to retrieve recipe details");
            assertThat(client.recipeDetails(1).getTitle()).isEqualTo("First Recipe");
        }

        @Test
        void recipeDetailsAsksSpoonacularOnceForTheSameRecipe() {
            spoonacular.expect(requestTo("https://api.spoonacular.com/recipes/716429/information?includeNutrition=true&addWinePairing=false"))
                    .andRespond(withSuccess(spoonacularRecipe(716429, "Pasta with Garlic"), APPLICATION_JSON));

            final RecipeDetailsDTO first = client.recipeDetails(716429);
            final RecipeDetailsDTO again = client.recipeDetails(716429);

            assertThat(again).usingRecursiveComparison().isEqualTo(first);
            assertThat(again).isNotSameAs(first);
        }

        @Test
        void recipeDetailsAsksSpoonacularAgainForAnotherRecipe() {
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/1/information?")))
                    .andRespond(withSuccess(spoonacularRecipe(1, "First Recipe"), APPLICATION_JSON));
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/2/information?")))
                    .andRespond(withSuccess(spoonacularRecipe(2, "Second Recipe"), APPLICATION_JSON));

            assertThat(client.recipeDetails(1).getTitle()).isEqualTo("First Recipe");
            assertThat(client.recipeDetails(2).getTitle()).isEqualTo("Second Recipe");
        }

        // Spoonacular charges nothing for an error answer, so keeping one would save nothing.
        @Test
        void recipeDetailsAsksSpoonacularAgainForAnIdItDoesNotKnow() {
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/999999999/information"))).andRespond(withResourceNotFound());
            spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/999999999/information"))).andRespond(withResourceNotFound());

            assertThatThrownBy(() -> client.recipeDetails(999999999)).hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);
            assertThatThrownBy(() -> client.recipeDetails(999999999)).hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);
        }

        // Random trivia and random jokes are new each time, so they never come from the recipe cache.
        @Test
        void randomTriviaAsksSpoonacularEveryTime() {
            spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random")).andRespond(withSuccess(TRIVIA, APPLICATION_JSON));
            spoonacular.expect(requestTo("https://api.spoonacular.com/food/trivia/random"))
                    .andRespond(withSuccess("{\"text\": \"Bananas are berries.\"}", APPLICATION_JSON));

            assertThat(client.randomTrivia()).contains("Honey never spoils.");
            assertThat(client.randomTrivia()).contains("Bananas are berries.");
        }

        @Test
        void randomJokeAsksSpoonacularEveryTime() {
            spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random")).andRespond(withSuccess("{\"text\": \"Why?\"}", APPLICATION_JSON));
            spoonacular.expect(requestTo("https://api.spoonacular.com/food/jokes/random"))
                    .andRespond(withSuccess("{\"text\": \"Because.\"}", APPLICATION_JSON));

            assertThat(client.randomJoke()).contains("Why?");
            assertThat(client.randomJoke()).contains("Because.");
        }
    }
}
