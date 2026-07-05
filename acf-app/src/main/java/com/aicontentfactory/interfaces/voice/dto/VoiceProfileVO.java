package com.aicontentfactory.interfaces.voice.dto;

import com.aicontentfactory.domain.voice.model.VoiceProfile;
import lombok.Value;

/**
 * 音色档案视图对象。
 */
@Value(staticConstructor = "of")
public class VoiceProfileVO {
    Long id;
    Long userId;
    String name;
    Long sourceMaterialId;
    String supportedLanguages;
    String provider;
    String providerVoiceId;
    String status;

    public static VoiceProfileVO from(VoiceProfile profile) {
        return VoiceProfileVO.of(
                profile.getId(),
                profile.getUserId(),
                profile.getName(),
                profile.getSourceMaterialId(),
                profile.getSupportedLanguages(),
                profile.getProvider(),
                profile.getProviderVoiceId(),
                profile.getStatus()
        );
    }
}
