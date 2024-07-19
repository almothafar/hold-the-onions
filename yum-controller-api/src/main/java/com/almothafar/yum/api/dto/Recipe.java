package com.almothafar.yum.api.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class Recipe extends BaseDTO {
    private int id;
    private String title;
    private String image;
}
