package com.aicontentfactory.interfaces.content.dto;

import lombok.Data;

/**
 * 内容解析请求。
 */
@Data
public class ParseContentRequest {
    private String sourceType;
    private String referenceUrl;
    private String rawText;
    private String language;
    private String pipelineMode;
    private String platform;
}
