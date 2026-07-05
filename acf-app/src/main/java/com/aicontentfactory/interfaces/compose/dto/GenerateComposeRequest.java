package com.aicontentfactory.interfaces.compose.dto;

import lombok.Data;

/**
 * 成片合成生成请求。
 */
@Data
public class GenerateComposeRequest {
    private String coverTitle;
    private String coverSubtitle;
    private String subtitleText;
    private String subtitleLanguage;
    private Long bgmMaterialId;
    private String templateCode;
    private Boolean smartClipEnabled;
}
