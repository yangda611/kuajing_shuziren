package com.aicontentfactory.interfaces.publish.dto;

import lombok.Data;

/**
 * 绑定平台账号请求。
 */
@Data
public class BindAccountRequest {
    private String platform;
    private String platformAccountId;
}
