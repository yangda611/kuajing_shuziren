package com.aicontentfactory.domain.voice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 声音克隆音色档案聚合。
 * t_voice_profile 表的领域映射。
 */
@Getter
@AllArgsConstructor
@Builder
public class VoiceProfile {
    private Long id;
    private Long userId;
    private String name;
    private Long sourceMaterialId;
    private String supportedLanguages;
    private String provider;
    private String providerVoiceId;
    private String status;

    /**
     * 创建一份音色档案。
     */
    public static VoiceProfile create(Long userId, String name, String supportedLanguages) {
        return VoiceProfile.builder()
                .userId(userId)
                .name(name)
                .supportedLanguages(supportedLanguages != null ? supportedLanguages : "zh")
                .status("CLONING")
                .build();
    }

    /**
     * 设置克隆完成后的服务商音色ID。
     */
    public void setProviderVoiceId(String provider, String providerVoiceId) {
        this.provider = provider;
        this.providerVoiceId = providerVoiceId;
        this.status = "READY";
    }

    /**
     * 标记克隆失败。
     */
    public void markFailed() {
        this.status = "FAILED";
    }
}
