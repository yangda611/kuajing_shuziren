package com.aicontentfactory.interfaces.voice.dto;

import lombok.Data;

/**
 * 配音生成请求。
 */
@Data
public class GenerateVoiceRequest {
    private Long voiceProfileId;
    private String emotion;
    private Double speed;
    private String language;
}
