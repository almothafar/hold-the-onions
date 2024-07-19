package com.almothafar.yum.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class PaginatedResponse<T extends BaseDTO> {
    @JsonAlias("results")
    private List<T> result;
    @JsonAlias("offset")
    private int pageNo;
    @JsonAlias("number")
    private int pageSize;
    @JsonAlias("pageSize")
    private int total;
}
