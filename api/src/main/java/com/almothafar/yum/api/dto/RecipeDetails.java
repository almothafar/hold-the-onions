package com.almothafar.yum.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class RecipeDetails extends Recipe {
    private Integer servings;
    private Integer readyInMinutes;
    private Integer cookingMinutes;
    private Integer preparationMinutes;
    private Float healthScore;
    @JsonAlias("spoonacularScore")
    private Double rating;
    @JsonAlias("pricePerServing")
    private Float price;
    private Nutrition nutrition;
    private Boolean glutenFree;
}
