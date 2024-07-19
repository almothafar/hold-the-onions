package com.almothafar.yum.api.dto;

import lombok.Data;

@Data
public class NutritionUnit extends BaseDTO {
    private String name;
    private Float amount;
    private String unit;
    private Float percentOfDailyNeeds;
}
