package com.almothafar.yum.api.dto;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class NutritionUnitDTO extends BaseDTO {
    private String name;
    private Double amount;
    private String unit;
    private Float percentOfDailyNeeds;
}
