package com.aicontentfactory.interfaces.avatar.dto;

import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import lombok.Value;

/**
 * 数字人形象档案视图对象。
 */
@Value(staticConstructor = "of")
public class AvatarProfileVO {
    Long id;
    Long userId;
    String name;
    Long sourceMaterialId;
    String provider;
    String providerAvatarId;
    String status;

    public static AvatarProfileVO from(AvatarProfile profile) {
        return AvatarProfileVO.of(
                profile.getId(),
                profile.getUserId(),
                profile.getName(),
                profile.getSourceMaterialId(),
                profile.getProvider(),
                profile.getProviderAvatarId(),
                profile.getStatus()
        );
    }
}
