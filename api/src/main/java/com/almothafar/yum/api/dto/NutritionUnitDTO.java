package com.almothafar.yum.api.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

@Data
@Accessors(chain = true)
public class NutritionUnitDTO extends BaseDTO {
    private String name;
    private BigDecimal amount;
    private String unit;
    private BigDecimal percentOfDailyNeeds;
}
