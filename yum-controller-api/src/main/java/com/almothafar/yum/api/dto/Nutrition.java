package com.almothafar.yum.api.dto;

import lombok.Data;

import java.util.List;

@Data
public class Nutrition extends BaseDTO {
    private List<NutritionUnit> nutrients;
    private List<NutritionUnit> properties;
    private List<Ingredient> ingredients;
    private NutritionUnit weight;
}
