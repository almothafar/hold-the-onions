package com.almothafar.yum.api.model;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class PaginatedResponse<T> extends BaseModel {
    private List<T> result;
    private int pageNo;
    private int pageSize;
    private int total;
}
