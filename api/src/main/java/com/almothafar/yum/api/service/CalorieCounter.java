package com.almothafar.yum.api.service;

import com.almothafar.yum.api.dto.NutritionDTO;
import com.almothafar.yum.api.dto.NutritionUnitDTO;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

/**
 * Counts a recipe's calories, from its own nutrients, and its calculated calories, from its ingredients' nutrients. A Calories nutrient without an amount
 * makes the count unknown: leaving it out would answer a number that looks known but isn't.
 */
final class CalorieCounter {
    // Spoonacular's name for the nutrient, matched without case.
    private static final String CALORIES = "Calories";

    private CalorieCounter() {
    }

    /**
     * Sets the recipe's calories and calculated calories; each is null when it is unknown.
     *
     * @param recipe the recipe, with any excluded ingredients already removed
     * @return the same recipe
     */
    static RecipeDetailsDTO count(RecipeDetailsDTO recipe) {
        final NutritionDTO nutrition = recipe.getNutrition();

        return recipe.setCalories(calories(nutrition)).setCalculatedCalories(calculatedCalories(nutrition));
    }

    private static BigDecimal calories(NutritionDTO nutrition) {
        if (isNull(nutrition) || isNull(nutrition.getNutrients())) {
            return null;
        }

        return sum(nutrition.getNutrients().stream());
    }

    private static BigDecimal calculatedCalories(NutritionDTO nutrition) {
        if (isNull(nutrition) || isNull(nutrition.getIngredients())) {
            return null;
        }

        final Stream<NutritionUnitDTO> nutrients = nutrition.getIngredients().stream()
                .filter(ingredient -> nonNull(ingredient.getNutrients()))
                .flatMap(ingredient -> ingredient.getNutrients().stream());

        return sum(nutrients);
    }

    private static BigDecimal sum(Stream<NutritionUnitDTO> nutrients) {
        final List<BigDecimal> amounts = nutrients.filter(CalorieCounter::isCalories).map(NutritionUnitDTO::getAmount).toList();

        return amounts.stream().anyMatch(Objects::isNull) ? null : amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // A nutrient without a name isn't calories.
    private static boolean isCalories(NutritionUnitDTO nutrient) {
        return CALORIES.equalsIgnoreCase(nutrient.getName());
    }
}
