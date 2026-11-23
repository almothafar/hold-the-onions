package com.almothafar.yum.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

@Data
@NoArgsConstructor
@Accessors(chain = true)
public class RecipeDetailsDTO extends RecipeDTO {
    private Integer servings;
    private Integer readyInMinutes, cookingMinutes, preparationMinutes;
    private BigDecimal healthScore;
    @JsonAlias("spoonacularScore")
    private BigDecimal rating;
    @JsonAlias("pricePerServing")
    private BigDecimal price;
    private NutritionDTO nutrition;
    private Boolean glutenFree;

    // TODO business logic shouldn't happen in DTOs, we can move it later
    public BigDecimal getCalories() {
        if (isNull(nutrition) || isNull(nutrition.getNutrients())) {
            return null;
        }

        return nutrition.getNutrients().stream().parallel()
                .filter(RecipeDetailsDTO::isCalories)
                .map(NutritionUnitDTO::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getCalculatedCalories() {
        if (isNull(nutrition) || isNull(nutrition.getIngredients())) {
            return null;
        }

        return nutrition.getIngredients().stream().parallel()
                .filter(ingredient -> nonNull(ingredient.getNutrients()))
                .flatMap(ingredient -> ingredient.getNutrients().stream())
                .filter(RecipeDetailsDTO::isCalories)
                .map(NutritionUnitDTO::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // A nutrient without a name isn't calories.
    private static boolean isCalories(NutritionUnitDTO nutrient) {
        return "calories".equalsIgnoreCase(nutrient.getName());
    }
}
