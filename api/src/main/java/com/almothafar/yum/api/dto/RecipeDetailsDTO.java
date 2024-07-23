package com.almothafar.yum.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

@Data
@NoArgsConstructor
@Accessors(chain = true)
public class RecipeDetailsDTO extends RecipeDTO {
    private Integer servings;
    private Integer readyInMinutes, cookingMinutes, preparationMinutes;
    private Float healthScore;
    @JsonAlias("spoonacularScore")
    private Double rating;
    @JsonAlias("pricePerServing")
    private Float price;
    private NutritionDTO nutrition;
    private Boolean glutenFree;

    // TODO business logic shouldn't happen in DTOs, we can move it later
    public Double getCalories() {
        if (isNull(nutrition) || isNull(nutrition.getNutrients())) {
            return null;
        }

        return nutrition.getNutrients().stream().parallel()
                .filter(nutrition -> nutrition.getName().equalsIgnoreCase("calories"))
                .mapToDouble(NutritionUnitDTO::getAmount)
                .sum();
    }

    public Double getCalculatedCalories() {
        if (isNull(nutrition) || isNull(nutrition.getIngredients())) {
            return null;
        }

        return nutrition.getIngredients().stream().parallel()
                .filter(ingredient -> nonNull(ingredient.getNutrients()))
                .flatMap(ingredient -> ingredient.getNutrients().stream())
                .filter(nutrition -> nutrition.getName().equalsIgnoreCase("calories"))
                .mapToDouble(NutritionUnitDTO::getAmount)
                .sum();
    }
}
