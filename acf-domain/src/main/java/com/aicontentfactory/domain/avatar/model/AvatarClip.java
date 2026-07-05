package com.aicontentfactory.domain.avatar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 数字人口播片段实体。
 * t_avatar_clip 表的领域映射。
 */
@Getter
@AllArgsConstructor
@Builder
public class AvatarClip {
    private Long id;
    private String traceId;
    private Long voiceClipId;
    private Long avatarProfileId;
    private String videoUrl;
    private String status;
    private LocalDateTime expireTime;

    /**
     * 创建数字人口播片段。
     */
    public static AvatarClip create(String traceId, Long voiceClipId, Long avatarProfileId) {
        return AvatarClip.builder()
                .traceId(traceId)
                .voiceClipId(voiceClipId)
                .avatarProfileId(avatarProfileId)
                .status("PENDING")
                .expireTime(LocalDateTime.now().plusHours(24))
                .build();
    }

    /**
     * 设置生成完成的视频地址。
     */
    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
        this.status = "SUCCESS";
    }

    /**
     * 标记生成失败。
     */
    public void markFailed() {
        this.status = "FAILED";
    }
}
