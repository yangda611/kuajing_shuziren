package com.aicontentfactory.interfaces.admin.dto;

import lombok.Data;

@Data
public class UpdateMaterialRequest {
    private String displayName;
    private String category;
    private String tags;
    private String status;
    private Integer sortOrder;
    private Long ownerUserId;
}
