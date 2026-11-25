package com.almothafar.yum.api.service;

import com.almothafar.yum.api.common.SpringJsonMapper;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.MealType;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestMatcher;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParamCount;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParamList;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// Spoonacular is replaced on the service's own RestClient, so the tests see the URL the service sends.
class RecipeServiceImpUnitTest {

    private MockRestServiceServer spoonacular;

    private RecipeServiceImp recipeService;

    private static Stream<Arguments> searchForRecipesPagesProvider() {
        return Stream.of(
                Arguments.of(1, 12, 0),
                Arguments.of(2, 12, 12),
                Arguments.of(3, 10, 20),
                Arguments.of(76, 12, 900) // the last page Spoonacular can reach at 12 per page
        );
    }

    private static Stream<Arguments> searchForRecipesPagesOutOfReachProvider() {
        return Stream.of(
                Arguments.of(77, 12, "Page number must be at most 76 for a page size of 12"),
                Arguments.of(20, 50, "Page number must be at most 19 for a page size of 50"),
                Arguments.of(Integer.MAX_VALUE, 50, "Page number must be at most 19 for a page size of 50") // its offset would overflow an int
        );
    }

    private static Stream<Arguments> searchForRecipesLastPageProvider() {
        return Stream.of(
                Arguments.of(36, 12, 3),
                Arguments.of(37, 12, 4),
                Arguments.of(912, 12, 76),
                Arguments.of(913, 12, 76), // Spoonacular skips at most 900 results, so page 77 is out of its reach
                Arguments.of(2000, 50, 19),
                Arguments.of(0, 12, 1) // a search that found nothing still has its first page
        );
    }

    private static Stream<Arguments> searchForRecipesBlankQueryProvider() {
        return Stream.of(
                Arguments.of(""),
                Arguments.of("   "),
                Arguments.of(" \t\n")
        );
    }

    // A page of a search as Spoonacular answers it, without the recipes.
    private static String spoonacularPage(int offset, int number, int totalResults) {
        return """
                {"results": [], "offset": %d, "number": %d, "totalResults": %d}
                """.formatted(offset, number, totalResults);
    }

    // A recipe as Spoonacular sends it with its nutrition, cut down to a few of its fields; "vegan" stands for the many the api doesn't read.
    private static String spoonacularRecipe(int id, String title) {
        return """
                {"id": %d, "title": "%s", "image": "https://img.spoonacular.com/recipes/%d-556x370.jpg", "servings": 2, "readyInMinutes": 45,
                 "spoonacularScore": 87.5, "pricePerServing": 163.15, "glutenFree": true, "vegan": false,
                 "nutrition": {
                   "nutrients": [{"name": "Calories", "amount": 584.46, "unit": "kcal", "percentOfDailyNeeds": 29.22}],
                   "ingredients": [{"id": 20081, "name": "flour", "amount": 0.5, "unit": "cups", "nutrients": [{"name": "Calories", "amount": 227.5, "unit": "kcal"}]}]
                 }}
                """.formatted(id, title, id);
    }

    private static RequestMatcher noQueryParam(String name) {
        return request -> assertThat(UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams()).doesNotContainKey(name);
    }

    @BeforeEach
    void setup() {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        spoonacular = MockRestServiceServer.bindTo(restClientBuilder).build();
        recipeService = new RecipeServiceImp(restClientBuilder, "MOCK-API-KEY", SpringJsonMapper.get());
    }

    @AfterEach
    void verifySpoonacularRequests() {
        spoonacular.verify();
    }

    @Test
    void searchForRecipesTests() {
        assertThatThrownBy(() -> recipeService.searchForRecipes(null, 1, 10))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", "Missing search parameters")
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST)
                .hasMessageContaining("Missing search parameters");

        assertThatThrownBy(() -> recipeService.searchForRecipes(new SearchParams(null), 1, 10))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", "Missing required parameter: \"query\"")
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST)
                .hasMessageContaining("Missing required parameter: \"query\"");
    }

    // A query of only spaces would have Spoonacular answer with every recipe it has, so it is as missing as an empty one.
    @ParameterizedTest
    @MethodSource("searchForRecipesBlankQueryProvider")
    void searchForRecipesWithABlankQueryIsABadRequest(String query) {
        assertThatThrownBy(() -> recipeService.searchForRecipes(new SearchParams(query), 1, 10))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", "Missing required parameter: \"query\"")
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST);
    }

    @ParameterizedTest
    @MethodSource("searchForRecipesPagesProvider")
    void searchForRecipesSkipsTheResultsOfThePagesBefore(int pageNo, int pageSize, int offset) {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("offset", String.valueOf(offset)))
                .andExpect(queryParam("number", String.valueOf(pageSize)))
                .andRespond(withSuccess(spoonacularPage(offset, pageSize, 1000), APPLICATION_JSON));

        final PaginatedResponse<RecipeDetailsDTO> page = recipeService.searchForRecipes(new SearchParams("honey"), pageNo, pageSize);

        assertThat(page.getPageNo()).isEqualTo(pageNo);
        assertThat(page.getPageSize()).isEqualTo(pageSize);
        assertThat(page.getTotal()).isEqualTo(1000);
    }

    @ParameterizedTest
    @MethodSource("searchForRecipesLastPageProvider")
    void searchForRecipesAnswersTheLastPageItCanReturn(int total, int pageSize, int lastPageNo) {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andRespond(withSuccess(spoonacularPage(0, pageSize, total), APPLICATION_JSON));

        final PaginatedResponse<RecipeDetailsDTO> page = recipeService.searchForRecipes(new SearchParams("honey"), 1, pageSize);

        assertThat(page.getLastPageNo()).isEqualTo(lastPageNo);
    }

    // Values are read from the URL as sent, so a space shows as %20.
    @Test
    void searchForRecipesSendsTheQueryAndEachSearchOptionOnceUnderSpoonacularsNames() {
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
                .andExpect(queryParamList("includeIngredients", contains("egg,brown%20sugar")))
                .andExpect(queryParamList("excludeIngredients", contains("nuts")))
                .andExpect(queryParamList("minCalories", contains("100")))
                .andExpect(queryParamList("maxCalories", contains("500")))
                .andExpect(queryParamList("type", contains("main%20course")))
                // The ones above, plus offset, number and addRecipeNutrition.
                .andExpect(queryParamCount(11))
                .andRespond(withSuccess(spoonacularPage(0, 12, 1), APPLICATION_JSON));

        recipeService.searchForRecipes(params, 1, 12);
    }

    // A brace is the user's text, not a URI template variable, so it is sent encoded.
    @Test
    void searchForRecipesSendsABraceInTheQueryOrAnIngredientAsText() {
        final SearchParams params = new SearchParams("{x}").setIncludeIngredients(new LinkedHashSet<>(List.of("{y}", "egg")));

        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(queryParamList("query", contains("%7Bx%7D")))
                .andExpect(queryParamList("includeIngredients", contains("%7By%7D,egg")))
                .andRespond(withSuccess(spoonacularPage(0, 12, 0), APPLICATION_JSON));

        recipeService.searchForRecipes(params, 1, 12);
    }

    @Test
    void searchForRecipesLeavesOutAnEmptyIngredientList() {
        final SearchParams params = new SearchParams("honey").setIncludeIngredients(Set.of()).setExcludeIngredients(Set.of("nuts"));

        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(noQueryParam("includeIngredients"))
                .andExpect(queryParamList("excludeIngredients", contains("nuts")))
                .andRespond(withSuccess(spoonacularPage(0, 12, 1), APPLICATION_JSON));

        recipeService.searchForRecipes(params, 1, 12);
    }

    @Test
    void searchForRecipesSendsTheKeyAndReadsTheRecipesWithTheirNutrition() {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(header("x-api-key", "MOCK-API-KEY"))
                .andExpect(queryParamList("addRecipeNutrition", contains("true")))
                .andRespond(withSuccess("""
                        {"results": [%s, %s], "offset": 12, "number": 12, "totalResults": 14}
                        """.formatted(spoonacularRecipe(1, "First Recipe"), spoonacularRecipe(2, "Second Recipe")), APPLICATION_JSON));

        final PaginatedResponse<RecipeDetailsDTO> page = recipeService.searchForRecipes(new SearchParams("pasta"), 2, 12);

        assertThat(page.getResult())
                .extracting(RecipeDetailsDTO::getId, RecipeDetailsDTO::getTitle)
                .containsExactly(tuple(1, "First Recipe"), tuple(2, "Second Recipe"));
        assertThat(page.getResult().getFirst().getCalories()).isEqualByComparingTo("584.46");
        assertThat(page.getPageNo()).isEqualTo(2);
        assertThat(page.getPageSize()).isEqualTo(12);
        assertThat(page.getTotal()).isEqualTo(14);
    }

    @Test
    void recipeDetailsAsksForTheRecipeWithItsNutritionAndWithoutWinePairing() {
        spoonacular.expect(requestTo("https://api.spoonacular.com/recipes/716429/information?includeNutrition=true&addWinePairing=false"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-api-key", "MOCK-API-KEY"))
                .andRespond(withSuccess(spoonacularRecipe(716429, "Pasta with Garlic"), APPLICATION_JSON));

        final RecipeDetailsDTO recipe = recipeService.recipeDetails(716429);

        assertThat(recipe.getId()).isEqualTo(716429);
        assertThat(recipe.getTitle()).isEqualTo("Pasta with Garlic");
        assertThat(recipe.getServings()).isEqualTo(2);
        assertThat(recipe.getGlutenFree()).isTrue();
        // Spoonacular's names: spoonacularScore and pricePerServing.
        assertThat(recipe.getRating()).isEqualByComparingTo("87.5");
        assertThat(recipe.getPrice()).isEqualByComparingTo("163.15");
        assertThat(recipe.getCalories()).isEqualByComparingTo("584.46");
        assertThat(recipe.getCalculatedCalories()).isEqualByComparingTo("227.5");
    }

    @Test
    void recipeDetailsAnswersNotFoundForAnIdSpoonacularDoesNotKnow() {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/999999999/information")))
                .andRespond(withResourceNotFound().contentType(APPLICATION_JSON).body("""
                        {"status": "failure", "code": 404, "message": "A recipe with the id 999999999 does not exist."}
                        """));

        assertThatThrownBy(() -> recipeService.recipeDetails(999999999))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", "There is no recipe with the id 999999999")
                .hasFieldOrPropertyWithValue("status", HttpStatus.NOT_FOUND);
    }

    // The status the search page tells a used-up quota by. MiscServiceImpUnitTest goes through each of Spoonacular's failures.
    @Test
    void searchForRecipesAnswersAUsedUpQuotaWithServiceUnavailable() {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch")))
                .andRespond(withStatus(HttpStatus.PAYMENT_REQUIRED).contentType(APPLICATION_JSON).body("""
                        {"status": "failure", "code": 402, "message": "Your daily points limit of 150 has been reached."}
                        """));

        assertThatThrownBy(() -> recipeService.searchForRecipes(new SearchParams("honey"), 1, 12))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", "Spoonacular's daily quota is used up; it resets at midnight UTC")
                .hasFieldOrPropertyWithValue("status", HttpStatus.SERVICE_UNAVAILABLE);
    }

    @ParameterizedTest
    @MethodSource("searchForRecipesPagesOutOfReachProvider")
    void searchForRecipesRejectsPagesBeyondSpoonacularsOffsetLimit(int pageNo, int pageSize, String reason) {
        // No request is expected: one would fail the call with an AssertionError, and verify() checks nothing was left.
        assertThatThrownBy(() -> recipeService.searchForRecipes(new SearchParams("honey"), pageNo, pageSize))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("reason", reason)
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST);
    }
}
