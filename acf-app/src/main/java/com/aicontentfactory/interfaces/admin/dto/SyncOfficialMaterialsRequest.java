package com.aicontentfactory.interfaces.admin.dto;

import lombok.Data;

@Data
public class SyncOfficialMaterialsRequest {
    private String prefix;
    private String category;
    private String tags;
}
