package com.almothafar.yum.api.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class IngredientDTO extends NutritionUnitDTO {
    private int id;
    private List<NutritionUnitDTO> nutrients;
}
