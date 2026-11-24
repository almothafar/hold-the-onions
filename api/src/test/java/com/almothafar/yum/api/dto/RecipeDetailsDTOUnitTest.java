package com.almothafar.yum.api.dto;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.almothafar.yum.api.common.RecipeTestData.getSampleWithCaloriesWithoutAmount;
import static com.almothafar.yum.api.common.RecipeTestData.getSampleWithNamelessNutrients;
import static com.almothafar.yum.api.common.RecipeTestData.getSingleSample;
import static org.assertj.core.api.Assertions.assertThat;

class RecipeDetailsDTOUnitTest {

    @Test
    void testTransitiveProperties() {
        final RecipeDetailsDTO recipeDetailsDTO = getSingleSample(1, "test recipe");

        assertThat(recipeDetailsDTO.getCalories()).isEqualTo(BigDecimal.valueOf(144.75));
        assertThat(recipeDetailsDTO.getCalculatedCalories()).isEqualTo(BigDecimal.valueOf(5.42)); // 0.32F + 5.1F
    }

    @Test
    void caloriesLeaveOutANutrientWithoutAName() {
        assertThat(getSampleWithNamelessNutrients(1, "test recipe").getCalories()).isEqualTo(BigDecimal.valueOf(144.75));
    }

    @Test
    void calculatedCaloriesLeaveOutAnIngredientsNutrientWithoutAName() {
        assertThat(getSampleWithNamelessNutrients(1, "test recipe").getCalculatedCalories()).isEqualTo(BigDecimal.valueOf(5.42));
    }

    @Test
    void caloriesAreUnknownWhenTheCaloriesNutrientHasNoAmount() {
        assertThat(getSampleWithCaloriesWithoutAmount(1, "test recipe").getCalories()).isNull();
    }

    @Test
    void calculatedCaloriesAreUnknownWhenAnIngredientsCaloriesNutrientHasNoAmount() {
        assertThat(getSampleWithCaloriesWithoutAmount(1, "test recipe").getCalculatedCalories()).isNull();
    }
}
