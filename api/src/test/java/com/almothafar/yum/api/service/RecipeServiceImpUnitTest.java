package com.almothafar.yum.api.service;

import com.almothafar.yum.api.client.SpoonacularClient;
import com.almothafar.yum.api.common.SpringJsonMapper;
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

import java.util.stream.Stream;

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

    // A page of a search as Spoonacular answers it, without the recipes.
    private static String spoonacularPage(int offset, int number, int totalResults) {
        return """
                {"results": [], "offset": %d, "number": %d, "totalResults": %d}
                """.formatted(offset, number, totalResults);
    }

    @BeforeEach
    void setup() {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        spoonacular = MockRestServiceServer.bindTo(restClientBuilder).build();
        recipeService = new RecipeServiceImp(new SpoonacularClient(restClientBuilder, "MOCK-API-KEY", SpringJsonMapper.get()));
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

        final RecipeDetailsDTO recipe = recipeService.recipeDetails(716429);

        assertThat(recipe.getId()).isEqualTo(716429);
        assertThat(recipe.getTitle()).isEqualTo("Pasta with Garlic");
    }
}
