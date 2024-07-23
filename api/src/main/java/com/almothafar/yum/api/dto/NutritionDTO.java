package com.almothafar.yum.api.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class NutritionDTO extends BaseDTO {
    private List<NutritionUnitDTO> nutrients, properties;
    private List<IngredientDTO> ingredients;
    private NutritionUnitDTO weight;
}
