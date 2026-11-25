package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.common.SpringJsonMapper;
import com.almothafar.yum.api.dto.IngredientDTO;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;
import com.almothafar.yum.api.service.RecipeService;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static com.almothafar.yum.api.common.RecipeTestData.getSingleSample;
import static java.util.Collections.emptyMap;
import static java.util.Collections.singleton;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecipeControllerUnitTest {

    private final String[] allowedParams = new String[]{"includeIngredients", "excludeIngredients", "minCalories"};

    @Mock
    private RecipeService recipeService;

    @Captor
    private ArgumentCaptor<SearchParams> searchParams;

    private RecipeController recipeController;

    private static Stream<Arguments> searchForRecipesSuccessScenariosProvider() {
        // Can't be empty, but just for future in case this happened
        final Map<String, String> emptyOptions = emptyMap();
        final SearchParams expectedParams1 = new SearchParams(null);

        // Bare minimum map for the request, this is actual basic call right now
        final Map<String, String> actualMinimumOptions = Map.of("query", "tomato");
        final SearchParams expectedParams2 = new SearchParams("tomato");

        // Real request with some valid params
        final Map<String, String> withValidParams = Map.of("query", "thyme", "includeIngredients", "egg", "excludeIngredients", "sugar,banana");
        final SearchParams expectedParams3 = new SearchParams("thyme").setIncludeIngredients(singleton("egg")).setExcludeIngredients(Set.of("sugar", "banana"));

        return Stream.of(
                // query, pageSize, pageNo, options, expected SearchParams, description
                Arguments.of("honey", 1, 10, emptyOptions, expectedParams1, "Default without any option"),
                Arguments.of("tomato", 2, 15, actualMinimumOptions, expectedParams2, "Default actual minimum params map"),
                Arguments.of("thyme", 3, 20, withValidParams, expectedParams3, "Some extra optional params map")
        );
    }

    private static Stream<Arguments> searchForRecipesFailureScenariosProvider() {
        // the key is valid, but value is invalid
        final Map<String, String> unknownOption = Map.of("query", "tomato", "extra", "true");

        // the key is valid, but value is invalid
        final Map<String, String> mapperFailure = Map.of("query", "tomato", "minCalories", "random");

        return Stream.of(
                // query, pageSize, pageNo, options, expected exception, error message
                Arguments.of("honey", 1, 10, unknownOption, ResponseStatusException.class, "Invalid or not allowed search parameters: [extra], Allowed Params: [excludeIngredients, includeIngredients, minCalories]"),
                Arguments.of("tomato", 2, 15, mapperFailure, ResponseStatusException.class, "Invalid Parameter values")
        );
    }

    private static Stream<Arguments> retrieveRecipeDetailsDataProvider() {
        return Stream.of(
                // exclude, calories, calculatedCalories, description
                Arguments.of(null, 144.75, 5.42, "No exclude"),
                Arguments.of(singleton("banana"), 144.75, 5.42, "Exclude not in the list of ingredient"),
                Arguments.of(singleton("flour"), 144.75, 0.32, "Exclude in the list of ingredient"),
                Arguments.of(singleton("FlOuR"), 144.75, 0.32, "Exclude in the list of ingredient, case insensitive")
        );
    }

    private static Stream<Arguments> retrieveRecipeDetailsWithoutIngredientsDataProvider() {
        final RecipeDetailsDTO withoutNutrition = getSingleSample(1, "First Recipe").setNutrition(null);
        final RecipeDetailsDTO withoutIngredients = getSingleSample(1, "First Recipe");
        withoutIngredients.getNutrition().setIngredients(null);

        return Stream.of(
                // recipe, description
                Arguments.of(withoutNutrition, "Recipe without nutrition data"),
                Arguments.of(withoutIngredients, "Nutrition data without ingredients")
        );
    }

    @BeforeEach
    void setup() {
        recipeController = new RecipeController(recipeService, SpringJsonMapper.get(), allowedParams, true);
    }

    @ParameterizedTest
    @MethodSource("searchForRecipesSuccessScenariosProvider")
    void searchForRecipesSuccessScenarios(
            String query,
            int pageNo,
            int pageSize,
            Map<String, String> options,
            SearchParams expectedParams,
            String description
    ) {
        when(recipeService.searchForRecipes(searchParams.capture(), anyInt(), anyInt())).thenReturn(getMockRecipeDetails());

        assertThat(recipeController.searchForRecipes(query, pageNo, pageSize, options))
                .as(description)
                .isNotNull()
                .isInstanceOf(PaginatedResponse.class)
                .extracting(PaginatedResponse::getResult)
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .hasSize(2)
                .first()
                .isInstanceOf(RecipeDetailsDTO.class);

        assertThat(searchParams.getValue())
                .isNotNull()
                .usingRecursiveComparison()
                .isEqualTo(expectedParams);

        verify(recipeService).searchForRecipes(searchParams.getValue(), pageNo, pageSize);
    }

    @Test
    void searchForRecipesSuccessWithInvalidParamsScenarios() {
        recipeController = new RecipeController(recipeService, SpringJsonMapper.get(), allowedParams, false);
        when(recipeService.searchForRecipes(searchParams.capture(), anyInt(), anyInt())).thenReturn(getMockRecipeDetails());

        final Map<String, String> unknownOption = Map.of("query", "tomato", "extra", "true");
        final SearchParams expectedParams = new SearchParams("tomato");

        assertThat(recipeController.searchForRecipes("tomato", 1, 10, unknownOption))
                .as("Even with invalid params, this can be ignored")
                .isNotNull()
                .isInstanceOf(PaginatedResponse.class)
                .extracting(PaginatedResponse::getResult)
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .hasSize(2)
                .first()
                .isInstanceOf(RecipeDetailsDTO.class);

        assertThat(searchParams.getValue())
                .isNotNull()
                .usingRecursiveComparison()
                .isEqualTo(expectedParams);

        verify(recipeService).searchForRecipes(searchParams.getValue(), 1, 10);
    }


    @ParameterizedTest
    @MethodSource("searchForRecipesFailureScenariosProvider")
    void searchForRecipesFailureScenarios(
            String query,
            int pageNo,
            int pageSize,
            Map<String, String> options,
            Class<?> expectedExceptionClass,
            String expectedExceptionMessage
    ) {
        assertThatThrownBy(() -> recipeController.searchForRecipes(query, pageNo, pageSize, options))
                .isInstanceOf(expectedExceptionClass)
                .hasFieldOrPropertyWithValue("reason", expectedExceptionMessage)
                .hasFieldOrPropertyWithValue("status", HttpStatus.BAD_REQUEST)
                .hasMessageContaining(expectedExceptionMessage);

        verify(recipeService, never()).searchForRecipes(any(), anyInt(), anyInt());
    }

    @ParameterizedTest
    @MethodSource("retrieveRecipeDetailsDataProvider")
    void retrieveRecipeDetailsTests(Set<String> excludeIngredients, Double expectedCalories, Double expectedCalculatedCalories, String description) {
        when(recipeService.recipeDetails(1)).thenReturn(getSingleSample(1, "First Recipe"));

        assertThat(recipeController.retrieveRecipeDetails(1, excludeIngredients))
                .as(description)
                .isNotNull()
                .satisfies(recipeDetails -> assertThat(recipeDetails.getCalories()).isEqualTo(BigDecimal.valueOf(expectedCalories)))
                .satisfies(recipeDetails -> assertThat(recipeDetails.getCalculatedCalories()).isEqualTo(BigDecimal.valueOf(expectedCalculatedCalories)));

    }

    @ParameterizedTest
    @MethodSource("retrieveRecipeDetailsWithoutIngredientsDataProvider")
    void retrieveRecipeDetailsExcludingFromRecipeWithoutIngredients(RecipeDetailsDTO recipe, String description) {
        when(recipeService.recipeDetails(1)).thenReturn(recipe);

        // Nothing to exclude, so the recipe comes back as it was: calculated calories stay unknown rather than becoming 0.
        assertThat(recipeController.retrieveRecipeDetails(1, singleton("flour")))
                .as(description)
                .isSameAs(recipe)
                .satisfies(recipeDetails -> assertThat(recipeDetails.getCalculatedCalories()).isNull());
    }

    @Test
    void retrieveRecipeDetailsKeepsIngredientsWithoutNameWhenExcluding() {
        final RecipeDetailsDTO recipe = getSingleSample(1, "First Recipe");
        recipe.getNutrition().getIngredients().get(1).setName(null);
        when(recipeService.recipeDetails(1)).thenReturn(recipe);

        assertThat(recipeController.retrieveRecipeDetails(1, singleton("flour")).getNutrition().getIngredients())
                .as("An ingredient without a name can't match an excluded one, so it stays")
                .extracting(IngredientDTO::getName)
                .containsExactly(null, "cinnamon");
    }

    private PaginatedResponse<RecipeDetailsDTO> getMockRecipeDetails() {
        final RecipeDetailsDTO recipeDetails1 = getSingleSample(1, "First Recipe");
        final RecipeDetailsDTO recipeDetails2 = getSingleSample(2, "Second Recipe");

        final List<RecipeDetailsDTO> result = List.of(recipeDetails1, recipeDetails2);
        return new PaginatedResponse<>(result, 1, 10, 2, 1);
    }
}