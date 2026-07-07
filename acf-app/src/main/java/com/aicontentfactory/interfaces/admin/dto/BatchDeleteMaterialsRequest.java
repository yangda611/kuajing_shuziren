package com.aicontentfactory.interfaces.admin.dto;

import lombok.Data;

import java.util.List;

@Data
public class BatchDeleteMaterialsRequest {
    private List<Long> ids;
}
