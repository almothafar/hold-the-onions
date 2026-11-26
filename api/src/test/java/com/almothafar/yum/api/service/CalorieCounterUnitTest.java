package com.almothafar.yum.api.service;

import com.almothafar.yum.api.dto.RecipeDetailsDTO;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.almothafar.yum.api.common.RecipeTestData.getSampleWithCaloriesWithoutAmount;
import static com.almothafar.yum.api.common.RecipeTestData.getSampleWithNamelessNutrients;
import static com.almothafar.yum.api.common.RecipeTestData.getSingleSample;
import static org.assertj.core.api.Assertions.assertThat;

class CalorieCounterUnitTest {

    @Test
    void countAddsUpTheRecipesCaloriesAndItsIngredientsCalories() {
        final RecipeDetailsDTO recipe = CalorieCounter.count(getSingleSample(1, "test recipe"));

        assertThat(recipe.getCalories()).isEqualTo(BigDecimal.valueOf(144.75));
        assertThat(recipe.getCalculatedCalories()).isEqualTo(BigDecimal.valueOf(5.42)); // 0.32F + 5.1F
    }

    @Test
    void countMatchesTheCaloriesNutrientWithoutCase() {
        final RecipeDetailsDTO recipe = getSingleSample(1, "test recipe");
        recipe.getNutrition().getNutrients().getFirst().setName("CALORIES");
        recipe.getNutrition().getIngredients().getFirst().getNutrients().getFirst().setName("calories");

        CalorieCounter.count(recipe);

        assertThat(recipe.getCalories()).isEqualTo(BigDecimal.valueOf(144.75));
        assertThat(recipe.getCalculatedCalories()).isEqualTo(BigDecimal.valueOf(5.42));
    }

    @Test
    void caloriesLeaveOutANutrientWithoutAName() {
        assertThat(CalorieCounter.count(getSampleWithNamelessNutrients(1, "test recipe")).getCalories()).isEqualTo(BigDecimal.valueOf(144.75));
    }

    @Test
    void calculatedCaloriesLeaveOutAnIngredientsNutrientWithoutAName() {
        assertThat(CalorieCounter.count(getSampleWithNamelessNutrients(1, "test recipe")).getCalculatedCalories()).isEqualTo(BigDecimal.valueOf(5.42));
    }

    @Test
    void calculatedCaloriesLeaveOutAnIngredientWithoutNutrients() {
        final RecipeDetailsDTO recipe = getSingleSample(1, "test recipe");
        recipe.getNutrition().getIngredients().getFirst().setNutrients(null);

        assertThat(CalorieCounter.count(recipe).getCalculatedCalories()).isEqualTo(BigDecimal.valueOf(0.32)); // cinnamon's, without flour's 5.1
    }

    @Test
    void caloriesAreUnknownWhenTheCaloriesNutrientHasNoAmount() {
        assertThat(CalorieCounter.count(getSampleWithCaloriesWithoutAmount(1, "test recipe")).getCalories()).isNull();
    }

    @Test
    void calculatedCaloriesAreUnknownWhenAnIngredientsCaloriesNutrientHasNoAmount() {
        assertThat(CalorieCounter.count(getSampleWithCaloriesWithoutAmount(1, "test recipe")).getCalculatedCalories()).isNull();
    }

    @Test
    void bothAreUnknownForARecipeWithoutNutrition() {
        final RecipeDetailsDTO recipe = CalorieCounter.count(getSingleSample(1, "test recipe").setNutrition(null));

        assertThat(recipe.getCalories()).isNull();
        assertThat(recipe.getCalculatedCalories()).isNull();
    }
}
