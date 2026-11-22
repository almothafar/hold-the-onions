package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.model.MealType;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;
import com.almothafar.yum.api.service.RecipeService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Stream;

import static com.almothafar.yum.api.common.RecipeTestData.getSingleSample;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// The controller over HTTP with the service replaced: the status, reason and body a client gets. MockMvc has no error page, so a ResponseStatusException
// shows as its status and reason (hasErrorMessage), not as the error JSON the running api sends.
@WebMvcTest(RecipeController.class)
class RecipeControllerWebMvcTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private RecipeService recipeService;

    private static Stream<Arguments> searchForRecipesPagesOutOfRangeProvider() {
        return Stream.of(
                Arguments.of("pageNo", "0", "Page number must be greater than 0"),
                Arguments.of("pageSize", "4", "must be greater than or equal to 5"),
                Arguments.of("pageSize", "51", "must be less than or equal to 50")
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
                Arguments.of("/recipes?query=pasta&pageNo=two"),
                Arguments.of("/recipes?query=pasta&pageSize=ten"),
                Arguments.of("/recipes/pasta")
        );
    }

    @Test
    void searchForRecipesPassesTheQueryPageAndSearchOptionsOnAndAnswersThePage() {
        when(recipeService.searchForRecipes(any(), anyInt(), anyInt())).thenReturn(new PaginatedResponse<>(List.of(getSingleSample(1, "First Recipe")), 2, 12, 14));

        assertThat(mvc.get().uri("/recipes?query=pasta&pageNo=2&pageSize=12&includeIngredients=egg, brown sugar&mealType=main course"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"pageNo": 2, "pageSize": 12, "total": 14, "result": [{"id": 1, "title": "First Recipe", "calories": 144.75, "calculatedCalories": 5.42}]}
                        """);

        final ArgumentCaptor<SearchParams> params = ArgumentCaptor.forClass(SearchParams.class);
        verify(recipeService).searchForRecipes(params.capture(), eq(2), eq(12));
        assertThat(params.getValue().getQuery()).isEqualTo("pasta");
        assertThat(params.getValue().getIncludeIngredients()).containsExactly("egg", "brown sugar");
        assertThat(params.getValue().getMealType()).isEqualTo(MealType.MAIN_COURSE);
    }

    @Test
    void searchForRecipesAsksForTheFirstPageOfTenByDefault() {
        when(recipeService.searchForRecipes(any(), anyInt(), anyInt())).thenReturn(new PaginatedResponse<>(List.of(), 1, 10, 0));

        assertThat(mvc.get().uri("/recipes?query=pasta")).hasStatusOk();

        verify(recipeService).searchForRecipes(any(), eq(1), eq(10));
    }

    @Test
    void searchForRecipesWithoutAQueryIsABadRequest() {
        assertThat(mvc.get().uri("/recipes")).hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(recipeService);
    }

    @ParameterizedTest
    @MethodSource("searchForRecipesPagesOutOfRangeProvider")
    void searchForRecipesRejectsAPageOutOfRange(String param, String value, String message) {
        assertThat(mvc.get().uri("/recipes?query=pasta&{param}={value}", param, value))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.error")
                .asString()
                .contains(message);

        verifyNoInteractions(recipeService);
    }

    @ParameterizedTest
    @MethodSource("searchForRecipesRejectedOptionsProvider")
    void searchForRecipesRejectsAnUnknownOptionOrAValueItCannotRead(String param, String value, String reason) {
        assertThat(mvc.get().uri("/recipes?query=pasta&{param}={value}", param, value))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasErrorMessage(reason);

        verifyNoInteractions(recipeService);
    }

    @Test
    void searchForRecipesAnswersTheServicesBadRequestWithItsReason() {
        final String reason = "Page number must be at most 76 for a page size of 12";
        when(recipeService.searchForRecipes(any(), anyInt(), anyInt())).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, reason));

        assertThat(mvc.get().uri("/recipes?query=pasta&pageNo=77&pageSize=12"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasErrorMessage(reason);
    }

    @ParameterizedTest
    @MethodSource("notANumberProvider")
    void aNumberThatIsNotANumberIsABadRequest(String uri) {
        assertThat(mvc.get().uri(uri)).hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(recipeService);
    }

    @Test
    void retrieveRecipeDetailsLeavesOutTheExcludedIngredientsGivenAsAList() {
        when(recipeService.recipeDetails(1)).thenReturn(getSingleSample(1, "First Recipe"));

        // Matched without case and trimmed, so flour and salt go and cinnamon's calories are all that is left.
        assertThat(mvc.get().uri("/recipes/1?excludeIngredients=FLOUR, salt"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"id": 1, "title": "First Recipe", "calories": 144.75, "calculatedCalories": 0.32, "nutrition": {"ingredients": [{"name": "cinnamon"}]}}
                        """);
    }
}
