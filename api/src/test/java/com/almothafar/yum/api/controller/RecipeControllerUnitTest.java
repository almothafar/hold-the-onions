package com.almothafar.yum.api.controller;

import com.almothafar.yum.api.dto.RecipeDetails;
import com.almothafar.yum.api.model.PaginatedResponse;
import com.almothafar.yum.api.model.SearchParams;
import com.almothafar.yum.api.service.RecipeService;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static java.util.Collections.emptyMap;
import static java.util.Collections.singleton;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecipeControllerUnitTest {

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

    @BeforeEach
    void setup() {
        recipeController = new RecipeController(recipeService, new String[]{"includeIngredients", "excludeIngredients"}, true);
        when(recipeService.searchForRecipes(searchParams.capture(), anyInt(), anyInt())).thenReturn(getMockRecipeDetails());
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
        assertThat(recipeController.searchForRecipes(query, pageNo, pageSize, options))
                .as(description)
                .isNotNull()
                .isInstanceOf(PaginatedResponse.class)
                .extracting(PaginatedResponse::getResult)
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .hasSize(2)
                .first()
                .isInstanceOf(RecipeDetails.class);

        assertThat(searchParams.getValue())
                .isNotNull()
                .usingRecursiveComparison()
                .isEqualTo(expectedParams);
    }

    private PaginatedResponse<RecipeDetails> getMockRecipeDetails() {
        final RecipeDetails recipeDetails1 = new RecipeDetails();
        recipeDetails1.setId(1).setTitle("First Recipe");
        final RecipeDetails recipeDetails2 = new RecipeDetails();
        recipeDetails2.setId(2).setTitle("Second Recipe");

        final List<RecipeDetails> result = List.of(recipeDetails1, recipeDetails2);
        return new PaginatedResponse<>(result, 1, 10, 2);
    }
}