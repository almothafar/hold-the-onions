package com.almothafar.yum.api.model;

import com.almothafar.yum.api.mapper.StringToSetDeserializer;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Set;

@Data
@Accessors(chain = true)
public class SearchParams extends BaseModel {
    private final String query;

    private String sortBy;
    private String sortOrder;
    @JsonDeserialize(using = StringToSetDeserializer.class)
    private Set<String> excludeIngredients, includeIngredients;
    private Integer minCalories, maxCalories;
    private MealType mealType;

    @Override
    public String toString() {
        return String.join("&",
                "query=" + query,
                "sortBy=" + sortBy,
                "sortOrder=" + sortOrder,
                "includeIngredients=" + includeIngredients,
                "excludeIngredients=" + excludeIngredients,
                "minCalories=" + minCalories,
                "maxCalories=" + maxCalories,
                "mealType=" + mealType
        );
    }
}
