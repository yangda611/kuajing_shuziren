package com.aicontentfactory.interfaces.avatar.dto;

import lombok.Data;

/**
 * 数字人形象创建请求。
 */
@Data
public class CreateAvatarProfileRequest {
    private Long sourceMaterialId;
    private String name;
}
