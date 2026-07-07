package com.aicontentfactory.interfaces.material.dto;

import com.aicontentfactory.application.material.MaterialApplicationService;
import lombok.Value;

@Value(staticConstructor = "of")
public class MaterialUsageVO {
    Integer avatarVideoLimit;
    Integer audioLimit;
    Long avatarVideosUsed;
    Long audiosUsed;

    public static MaterialUsageVO from(MaterialApplicationService.MaterialUsage usage) {
        return of(usage.avatarVideoLimit(), usage.audioLimit(), usage.avatarVideosUsed(), usage.audiosUsed());
    }
}
