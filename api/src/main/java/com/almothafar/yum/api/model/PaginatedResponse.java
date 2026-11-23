package com.almothafar.yum.api.model;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class PaginatedResponse<T> extends BaseModel {
    private List<T> result;
    private int pageNo, pageSize, total;
    // The last page number the api can return for this search: the page of the last result, or an earlier one when the source can't reach that far.
    private int lastPageNo;
}
