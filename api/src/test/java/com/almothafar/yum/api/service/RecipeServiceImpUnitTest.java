package com.almothafar.yum.api.service;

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
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParamCount;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParamList;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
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

    // A page of a search as Spoonacular answers it, without the recipes.
    private static String spoonacularPage(int offset, int number, int totalResults) {
        return """
                {"results": [], "offset": %d, "number": %d, "totalResults": %d}
                """.formatted(offset, number, totalResults);
    }

    private static RequestMatcher noQueryParam(String name) {
        return request -> assertThat(UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams()).doesNotContainKey(name);
    }

    @BeforeEach
    void setup() {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        spoonacular = MockRestServiceServer.bindTo(restClientBuilder).build();
        recipeService = new RecipeServiceImp(restClientBuilder, "MOCK-API-KEY");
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

    @Test
    void searchForRecipesLeavesOutAnEmptyIngredientList() {
        final SearchParams params = new SearchParams("honey").setIncludeIngredients(Set.of()).setExcludeIngredients(Set.of("nuts"));

        spoonacular.expect(requestTo(startsWith("https://api.spoonacular.com/recipes/complexSearch?")))
                .andExpect(noQueryParam("includeIngredients"))
                .andExpect(queryParamList("excludeIngredients", contains("nuts")))
                .andRespond(withSuccess(spoonacularPage(0, 12, 1), APPLICATION_JSON));

        recipeService.searchForRecipes(params, 1, 12);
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
