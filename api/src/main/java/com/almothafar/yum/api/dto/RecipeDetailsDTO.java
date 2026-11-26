package com.almothafar.yum.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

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
    // Not in Spoonacular's answer: RecipeServiceImp counts them from the nutrition, after removing any excluded ingredients.
    private BigDecimal calories, calculatedCalories;
}
