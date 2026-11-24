package com.almothafar.yum.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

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

        return sumOfCalories(nutrition.getNutrients().stream().parallel());
    }

    public BigDecimal getCalculatedCalories() {
        if (isNull(nutrition) || isNull(nutrition.getIngredients())) {
            return null;
        }

        final Stream<NutritionUnitDTO> nutrients = nutrition.getIngredients().stream().parallel()
                .filter(ingredient -> nonNull(ingredient.getNutrients()))
                .flatMap(ingredient -> ingredient.getNutrients().stream());

        return sumOfCalories(nutrients);
    }

    // A Calories nutrient without an amount makes the sum unknown: leaving it out would answer a number that looks known but isn't.
    private static BigDecimal sumOfCalories(Stream<NutritionUnitDTO> nutrients) {
        final List<BigDecimal> amounts = nutrients.filter(RecipeDetailsDTO::isCalories).map(NutritionUnitDTO::getAmount).toList();

        return amounts.stream().anyMatch(Objects::isNull) ? null : amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // A nutrient without a name isn't calories.
    private static boolean isCalories(NutritionUnitDTO nutrient) {
        return "calories".equalsIgnoreCase(nutrient.getName());
    }
}
