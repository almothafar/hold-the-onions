package com.almothafar.yum.api.dto;

import lombok.Data;

import java.util.List;

@Data
public class Ingredient extends NutritionUnit {
    private int id;
    private List<NutritionUnit> nutrients;
}
