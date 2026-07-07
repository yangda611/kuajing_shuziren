package com.aicontentfactory.interfaces.admin.dto;

import lombok.Data;

import java.util.List;

@Data
public class BatchUpdateMaterialStatusRequest {
    private List<Long> ids;
    private String status;
}
