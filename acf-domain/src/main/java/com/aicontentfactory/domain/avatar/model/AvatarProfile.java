package com.aicontentfactory.domain.avatar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 数字人形象档案聚合。
 * t_avatar_profile 表的领域映射。
 */
@Getter
@AllArgsConstructor
@Builder
public class AvatarProfile {
    private Long id;
    private Long userId;
    private String name;
    private Long sourceMaterialId;
    private String provider;
    private String providerAvatarId;
    private String status;

    /**
     * 创建一份数字人形象档案。
     */
    public static AvatarProfile create(Long userId, String name) {
        return AvatarProfile.builder()
                .userId(userId)
                .name(name)
                .status("READY")
                .build();
    }

    /**
     * 设置服务商侧形象ID。
     */
    public void setProviderAvatarId(String provider, String providerAvatarId) {
        this.provider = provider;
        this.providerAvatarId = providerAvatarId;
        this.status = "READY";
    }

    /**
     * 标记生成失败。
     */
    public void markFailed() {
        this.status = "FAILED";
    }
}
