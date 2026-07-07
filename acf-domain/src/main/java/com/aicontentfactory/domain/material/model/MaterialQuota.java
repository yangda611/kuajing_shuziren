package com.aicontentfactory.domain.material.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class MaterialQuota {
    private Long id;
    private Long userId;
    private Integer avatarVideoLimit;
    private Integer audioLimit;

    public static MaterialQuota defaultsFor(Long userId) {
        return MaterialQuota.builder()
                .userId(userId)
                .avatarVideoLimit(1)
                .audioLimit(3)
                .build();
    }

    public static MaterialQuota emptyFor(Long userId) {
        return MaterialQuota.builder()
                .userId(userId)
                .avatarVideoLimit(0)
                .audioLimit(0)
                .build();
    }

    public MaterialQuota withLimits(Integer avatarVideoLimit, Integer audioLimit) {
        return MaterialQuota.builder()
                .id(id)
                .userId(userId)
                .avatarVideoLimit(avatarVideoLimit != null ? avatarVideoLimit : this.avatarVideoLimit)
                .audioLimit(audioLimit != null ? audioLimit : this.audioLimit)
                .build();
    }
}
