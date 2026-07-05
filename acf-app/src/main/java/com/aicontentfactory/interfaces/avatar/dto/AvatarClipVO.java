package com.aicontentfactory.interfaces.avatar.dto;

import com.aicontentfactory.domain.avatar.model.AvatarClip;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * 数字人口播片段视图对象。
 */
@Value(staticConstructor = "of")
public class AvatarClipVO {
    Long id;
    String traceId;
    Long voiceClipId;
    Long avatarProfileId;
    String videoUrl;
    String status;
    LocalDateTime expireTime;

    public static AvatarClipVO from(AvatarClip clip) {
        return AvatarClipVO.of(
                clip.getId(),
                clip.getTraceId(),
                clip.getVoiceClipId(),
                clip.getAvatarProfileId(),
                clip.getVideoUrl(),
                clip.getStatus(),
                clip.getExpireTime()
        );
    }
}
