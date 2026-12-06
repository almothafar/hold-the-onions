package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.MealType;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;
import com.almothafar.yum.api.service.RecipeService;

import org.assertj.core.api.AbstractStringAssert;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.almothafar.yum.api.common.RecipeTestData.getSampleWithCaloriesWithoutAmount;
import static com.almothafar.yum.api.common.RecipeTestData.getSampleWithNamelessNutrients;
import static com.almothafar.yum.api.common.RecipeTestData.getSingleSample;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// The controller over HTTP with the service replaced: the status and body a client gets, and for an error the problem-details body with its reason.
// MockMvc has no error page, so what reaches it is ProblemDetailsIntegrationTest's.
@WebMvcTest(RecipeController.class)
class RecipeControllerWebMvcTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private RecipeService recipeService;

    private static Stream<Arguments> searchForRecipesPagesOutOfRangeProvider() {
        return Stream.of(
                Arguments.of("pageNo=0", "pageNo: Page number must be greater than 0"),
                Arguments.of("pageSize=4", "pageSize: must be greater than or equal to 5"),
                Arguments.of("pageSize=51", "pageSize: must be less than or equal to 50"),
                // Each parameter out of bounds, in the order of their names.
                Arguments.of("pageSize=51&pageNo=0", "pageNo: Page number must be greater than 0, pageSize: must be less than or equal to 50")
        );
    }

    private static Stream<Arguments> searchForRecipesRejectedOptionsProvider() {
        return Stream.of(
                Arguments.of("extra", "true",
                        "Invalid or not allowed search parameters: [extra], Allowed Params: [excludeIngredients, includeIngredients, maxCalories, mealType, minCalories]"),
                Arguments.of("minCalories", "lots", "Invalid Parameter values"),
                Arguments.of("mealType", "brunch", "Invalid Parameter values")
        );
    }

    private static Stream<Arguments> notANumberProvider() {
        return Stream.of(
                Arguments.of("/recipes?query=pasta&pageNo=two", "pageNo"),
                Arguments.of("/recipes?query=pasta&pageSize=ten", "pageSize"),
                Arguments.of("/recipes/pasta", "id")
        );
    }

    // An error answers with a problem-details body, whose detail says what was wrong.
    private static AbstractStringAssert<?> assertBadRequestDetail(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return assertThat(result).bodyJson().extractingPath("$.detail").asString();
    }

    @Test
    void searchForRecipesPassesTheQueryPageAndSearchOptionsOnAndAnswersThePage() {
        when(recipeService.searchForRecipes(any(), anyInt(), anyInt())).thenReturn(new PaginatedResponse<>(List.of(getSingleSample(1, "First Recipe")), 2, 12, 14, 2));

        assertThat(mvc.get().uri("/recipes?query=pasta&pageNo=2&pageSize=12&includeIngredients=egg, brown sugar&mealType=main course"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"pageNo": 2, "pageSize": 12, "total": 14, "lastPageNo": 2, "result": [{"id": 1, "title": "First Recipe", "calories": 144.75, "calculatedCalories": 5.42}]}
                        """);

        final ArgumentCaptor<SearchParams> params = ArgumentCaptor.forClass(SearchParams.class);
        verify(recipeService).searchForRecipes(params.capture(), eq(2), eq(12));
        assertThat(params.getValue().getQuery()).isEqualTo("pasta");
        assertThat(params.getValue().getIncludeIngredients()).containsExactly("egg", "brown sugar");
        assertThat(params.getValue().getMealType()).isEqualTo(MealType.MAIN_COURSE);
    }

    @Test
    void searchForRecipesAsksForTheFirstPageOfTenByDefault() {
        when(recipeService.searchForRecipes(any(), anyInt(), anyInt())).thenReturn(new PaginatedResponse<>(List.of(), 1, 10, 0, 1));

        assertThat(mvc.get().uri("/recipes?query=pasta")).hasStatusOk();

        verify(recipeService).searchForRecipes(any(), eq(1), eq(10));
    }

    @Test
    void searchForRecipesWithoutAQueryIsABadRequest() {
        assertBadRequestDetail(mvc.get().uri("/recipes").exchange()).contains("'query'");

        verifyNoInteractions(recipeService);
    }

    @ParameterizedTest
    @MethodSource("searchForRecipesPagesOutOfRangeProvider")
    void searchForRecipesRejectsAPageOutOfRange(String params, String detail) {
        assertBadRequestDetail(mvc.get().uri("/recipes?query=pasta&" + params).exchange()).isEqualTo(detail);

        verifyNoInteractions(recipeService);
    }

    @ParameterizedTest
    @MethodSource("searchForRecipesRejectedOptionsProvider")
    void searchForRecipesRejectsAnUnknownOptionOrAValueItCannotRead(String param, String value, String reason) {
        assertBadRequestDetail(mvc.get().uri("/recipes?query=pasta&{param}={value}", param, value).exchange()).isEqualTo(reason);

        verifyNoInteractions(recipeService);
    }

    @Test
    void searchForRecipesAnswersTheServicesBadRequestWithItsReason() {
        final String reason = "Page number must be at most 76 for a page size of 12";
        when(recipeService.searchForRecipes(any(), anyInt(), anyInt())).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, reason));

        assertBadRequestDetail(mvc.get().uri("/recipes?query=pasta&pageNo=77&pageSize=12").exchange()).isEqualTo(reason);
    }

    @ParameterizedTest
    @MethodSource("notANumberProvider")
    void aNumberThatIsNotANumberIsABadRequestNamingTheParameter(String uri, String param) {
        assertBadRequestDetail(mvc.get().uri(uri).exchange()).contains("'" + param + "'");

        verifyNoInteractions(recipeService);
    }

    @Test
    void retrieveRecipeDetailsPassesTheExcludedIngredientsGivenAsAListOn() {
        // Split at the commas and trimmed. The service leaves them out, matched without case: RecipeServiceImpUnitTest.
        when(recipeService.recipeDetails(1, Set.of("FLOUR", "salt"))).thenReturn(getSingleSample(1, "First Recipe"));

        assertThat(mvc.get().uri("/recipes/1?excludeIngredients=FLOUR, salt"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"id": 1, "title": "First Recipe"}
                        """);
    }

    @Test
    void retrieveRecipeDetailsAnswersTheRecipesSource() {
        final RecipeDetailsDTO recipe = getSingleSample(1, "First Recipe").setSourceName("Foodista").setSourceUrl("https://www.foodista.com/recipe/1");
        when(recipeService.recipeDetails(1, Set.of())).thenReturn(recipe);

        assertThat(mvc.get().uri("/recipes/1"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"id": 1, "sourceName": "Foodista", "sourceUrl": "https://www.foodista.com/recipe/1"}
                        """);
    }

    @Test
    void retrieveRecipeDetailsAnswersARecipeWithANutrientWithoutAName() {
        when(recipeService.recipeDetails(1, Set.of())).thenReturn(getSampleWithNamelessNutrients(1, "First Recipe"));

        assertThat(mvc.get().uri("/recipes/1"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"id": 1, "title": "First Recipe", "calories": 144.75, "calculatedCalories": 5.42}
                        """);
    }

    @Test
    void retrieveRecipeDetailsAnswersARecipeWithACaloriesNutrientWithoutAnAmount() {
        when(recipeService.recipeDetails(1, Set.of())).thenReturn(getSampleWithCaloriesWithoutAmount(1, "First Recipe"));

        // Unknown calories are left out of the body, as for a recipe without nutrition data.
        assertThat(mvc.get().uri("/recipes/1"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"id": 1, "title": "First Recipe"}
                        """)
                .doesNotHavePath("$.calories")
                .doesNotHavePath("$.calculatedCalories");
    }
}
