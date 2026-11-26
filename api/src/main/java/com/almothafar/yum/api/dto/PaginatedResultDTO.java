package com.almothafar.yum.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class PaginatedResultDTO<T extends BaseDTO> {
    @JsonAlias("results")
    private List<T> result;
    // Spoonacular's offset, the number of results skipped; SpoonacularClient turns it back into a page number.
    private int offset;
    @JsonAlias("number")
    private int pageSize;
    @JsonAlias("totalResults")
    private int total;
}
