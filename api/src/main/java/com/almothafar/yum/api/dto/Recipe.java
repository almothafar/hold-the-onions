package com.almothafar.yum.api.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

@Data
@NoArgsConstructor
@Accessors(chain = true)
public class Recipe extends BaseDTO {
    private int id;
    private String title;
    private String image;
}
