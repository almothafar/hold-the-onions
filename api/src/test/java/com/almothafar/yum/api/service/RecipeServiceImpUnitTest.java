package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.RecipeCache;
import com.almothafar.yum.api.client.SpoonacularClient;
import com.almothafar.yum.api.common.SpringJsonMapper;
import com.almothafar.yum.api.common.TestRecipeCache;
import com.almothafar.yum.api.dto.IngredientDTO;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.InstantSource;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import static com.almothafar.yum.api.common.RecipeTestData.getSingleSample;
import static com.almothafar.yum.api.common.RecipeTestData.spoonacularPage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// Spoonacular is replaced on the client's RestClient, so the service works with the real client. SpoonacularClientUnitTest checks the URLs it sends.
class RecipeServiceImpUnitTest {

    private MockRestServiceServer spoonacular;

    private RecipeServiceImp recipeService;

    private static Stream<Arguments> searchForRecipesLastReachablePageProvider() {
        return Stream.of(
                Arguments.of(76, 12),
                Arguments.of(19, 50)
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

    private static Stream<Arguments> recipeDetailsExcludedIngredientsProvider() {
        return Stream.of(
                // exclude, calories, calculatedCalories, description
                Arguments.of(Set.of(), 144.75, 5.42, "No exclude"),
                Arguments.of(Set.of("banana"), 144.75, 5.42, "Exclude not in the list of ingredient"),
                Arguments.of(Set.of("flour"), 144.75, 0.32, "Exclude in the list of ingredient"),
                Arguments.of(Set.of("FlOuR"), 144.75, 0.32, "Exclude in the list of ingredient, case insensitive")
        );
    }

    private static Stream<Arguments> recipeDetailsWithoutIngredientsProvider() {
        final RecipeDetailsDTO withoutNutrition = getSingleSample(1, "First Recipe").setNutrition(null);
        final RecipeDetailsDTO withoutIngredients = getSingleSample(1, "First Recipe");
        withoutIngredients.getNutrition().setIngredients(null);

        return Stream.of(
                // recipe, description
                Arguments.of(withoutNutrition, "Recipe without nutrition data"),
                Arguments.of(withoutIngredients, "Nutrition data without ingredients")
        );
    }

    private static Stream<Arguments> recipeDetailsExcludedIngredientsInATurkishLocaleProvider() {
        return Stream.of(
                // excluded ingredient, cinnamon's name as Spoonacular sends it, description
                Arguments.of("CINNAMON", "cinnamon", "An excluded ingredient in capitals"),
                Arguments.of("cinnamon", "CINNAMON", "An ingredient's name in capitals")
        );
    }

    // A recipe as Spoonacular sends it: written by the api's mapper, it reads back as the same recipe.
    private static String spoonacularRecipe(RecipeDetailsDTO recipe) {
        return SpringJsonMapper.get().writeValueAsString(recipe);
    }

    // With the recipe cache switched off, every call reaches the stand-in Spoonacular.
    @BeforeEach
    void setup() {
        connect(TestRecipeCache.off());
    }

    private void connect(RecipeCache recipeCache) {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        spoonacular = MockRestServiceServer.bindTo(restClientBuilder).build();
        final SpoonacularClient client = new SpoonacularClient(restClientBuilder, "MOCK-API-KEY", SpringJsonMapper.get(), InstantSource.system(), recipeCache);
        recipeService = new RecipeServiceImp(client);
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

    @Test
    void searchForRecipesAnswersThePageSpoonacularSends() {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andRespond(withSuccess("""
                        {"results": [{"id": 1, "title": "First Recipe"}, {"id": 2, "title": "Second Recipe"}], "offset": 12, "number": 12, "totalResults": 26}
                        """, APPLICATION_JSON));

        final PaginatedResponse<RecipeDetailsDTO> page = recipeService.searchForRecipes(new SearchParams("pasta"), 2, 12);

        assertThat(page.getResult())
                .extracting(RecipeDetailsDTO::getId, RecipeDetailsDTO::getTitle)
                .containsExactly(tuple(1, "First Recipe"), tuple(2, "Second Recipe"));
        assertThat(page.getPageNo()).isEqualTo(2);
        assertThat(page.getPageSize()).isEqualTo(12);
        assertThat(page.getTotal()).isEqualTo(26);
        assertThat(page.getLastPageNo()).isEqualTo(3);
    }

    @ParameterizedTest
    @MethodSource("searchForRecipesLastPageProvider")
    void searchForRecipesAnswersTheLastPageItCanReturn(int total, int pageSize, int lastPageNo) {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andRespond(withSuccess(spoonacularPage(0, pageSize, total), APPLICATION_JSON));

        final PaginatedResponse<RecipeDetailsDTO> page = recipeService.searchForRecipes(new SearchParams("honey"), 1, pageSize);

        assertThat(page.getLastPageNo()).isEqualTo(lastPageNo);
    }

    // Page 76 at 12 per page starts at result 900, the most Spoonacular skips, so it is still asked for.
    @ParameterizedTest
    @MethodSource("searchForRecipesLastReachablePageProvider")
    void searchForRecipesAsksForTheLastPageSpoonacularCanReach(int pageNo, int pageSize) {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andRespond(withSuccess(spoonacularPage(900, pageSize, 2000), APPLICATION_JSON));

        final PaginatedResponse<RecipeDetailsDTO> page = recipeService.searchForRecipes(new SearchParams("honey"), pageNo, pageSize);

        assertThat(page.getPageNo()).isEqualTo(pageNo);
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

    @Test
    void recipeDetailsAnswersTheRecipeSpoonacularSends() {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/716429/information?")))
                .andRespond(withSuccess("""
                        {"id": 716429, "title": "Pasta with Garlic"}
                        """, APPLICATION_JSON));

        final RecipeDetailsDTO recipe = recipeService.recipeDetails(716429, Set.of());

        assertThat(recipe.getId()).isEqualTo(716429);
        assertThat(recipe.getTitle()).isEqualTo("Pasta with Garlic");
    }

    @ParameterizedTest
    @MethodSource("recipeDetailsExcludedIngredientsProvider")
    void recipeDetailsLeavesTheExcludedIngredientsOutOfTheCalculatedCalories(
            Set<String> excludeIngredients,
            double expectedCalories,
            double expectedCalculatedCalories,
            String description
    ) {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/1/information?")))
                .andRespond(withSuccess(spoonacularRecipe(getSingleSample(1, "First Recipe")), APPLICATION_JSON));

        assertThat(recipeService.recipeDetails(1, excludeIngredients))
                .as(description)
                .satisfies(recipe -> assertThat(recipe.getCalories()).isEqualByComparingTo(BigDecimal.valueOf(expectedCalories)))
                .satisfies(recipe -> assertThat(recipe.getCalculatedCalories()).isEqualByComparingTo(BigDecimal.valueOf(expectedCalculatedCalories)));
    }

    // The recipe cache keeps Spoonacular's answer, not the recipe the service took the excluded ingredients out of, so the next caller gets them all.
    @Test
    void recipeDetailsFromTheRecipeCacheKeepEveryIngredientAfterAnExclusion() {
        connect(TestRecipeCache.on());
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/1/information?")))
                .andRespond(withSuccess(spoonacularRecipe(getSingleSample(1, "First Recipe")), APPLICATION_JSON));

        assertThat(recipeService.recipeDetails(1, Set.of("flour")).getCalculatedCalories()).isEqualByComparingTo("0.32");
        assertThat(recipeService.recipeDetails(1, Set.of()).getCalculatedCalories()).isEqualByComparingTo("5.42");
    }

    @ParameterizedTest
    @MethodSource("recipeDetailsWithoutIngredientsProvider")
    void recipeDetailsExcludingFromARecipeWithoutIngredients(RecipeDetailsDTO recipe, String description) {
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/1/information?")))
                .andRespond(withSuccess(spoonacularRecipe(recipe), APPLICATION_JSON));

        // Nothing to exclude, so calculated calories stay unknown rather than becoming 0.
        assertThat(recipeService.recipeDetails(1, Set.of("flour")).getCalculatedCalories()).as(description).isNull();
    }

    @Test
    void recipeDetailsKeepsIngredientsWithoutNameWhenExcluding() {
        final RecipeDetailsDTO recipe = getSingleSample(1, "First Recipe");
        recipe.getNutrition().getIngredients().get(1).setName(null);
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/1/information?")))
                .andRespond(withSuccess(spoonacularRecipe(recipe), APPLICATION_JSON));

        assertThat(recipeService.recipeDetails(1, Set.of("flour")).getNutrition().getIngredients())
                .as("An ingredient without a name can't match an excluded one, so it stays")
                .extracting(IngredientDTO::getName)
                .containsExactly(null, "cinnamon");
    }

    // In a Turkish locale, toLowerCase() turns I into a dotless ı, so a match that follows the server's locale misses cinnamon.
    @ParameterizedTest
    @MethodSource("recipeDetailsExcludedIngredientsInATurkishLocaleProvider")
    void recipeDetailsMatchesTheExcludedIngredientsWhateverTheServersLocale(String excludedIngredient, String cinnamonName, String description) {
        final RecipeDetailsDTO recipe = getSingleSample(1, "First Recipe");
        recipe.getNutrition().getIngredients().get(2).setName(cinnamonName);
        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/1/information?")))
                .andRespond(withSuccess(spoonacularRecipe(recipe), APPLICATION_JSON));

        final Locale defaultLocale = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        try {
            assertThat(recipeService.recipeDetails(1, Set.of(excludedIngredient)).getNutrition().getIngredients())
                    .as(description)
                    .extracting(IngredientDTO::getName)
                    .containsExactly("flour", "salt");
        } finally {
            Locale.setDefault(defaultLocale);
        }
    }
}
