package com.almothafar.yum.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

@Data
@NoArgsConstructor
@Accessors(chain = true)
public class RecipeDetails extends Recipe {
    private Integer servings;
    private Integer readyInMinutes, cookingMinutes, preparationMinutes;
    private Float healthScore;
    @JsonAlias("spoonacularScore")
    private Double rating;
    @JsonAlias("pricePerServing")
    private Float price;
    private Nutrition nutrition;
    private Boolean glutenFree;
}
