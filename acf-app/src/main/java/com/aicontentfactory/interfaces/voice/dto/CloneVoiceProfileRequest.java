package com.aicontentfactory.interfaces.voice.dto;

import lombok.Data;

/**
 * 音色克隆请求。
 */
@Data
public class CloneVoiceProfileRequest {
    private Long sourceMaterialId;
    private String name;
    private String supportedLanguages;
}
