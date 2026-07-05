package com.aicontentfactory.domain.compose.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 成片合成作品实体。
 * t_compose_work 表的领域映射。
 */
@Getter
@AllArgsConstructor
@Builder
public class ComposeWork {
    private Long id;
    private String traceId;
    private Long avatarClipId;
    private String coverTitle;
    private String coverSubtitle;
    private String subtitleText;
    private String subtitleLanguage;
    private Long bgmMaterialId;
    private String templateCode;
    private Boolean smartClipEnabled;
    private String finalVideoUrl;
    private String status;
    private LocalDateTime expireTime;

    /**
     * 创建成片合成作品。
     */
    public static ComposeWork create(String traceId, Long avatarClipId) {
        return ComposeWork.builder()
                .traceId(traceId)
                .avatarClipId(avatarClipId)
                .smartClipEnabled(false)
                .status("PENDING")
                .expireTime(LocalDateTime.now().plusHours(72))
                .build();
    }

    /**
     * 设置合成完成的视频地址。
     */
    public void setFinalVideoUrl(String finalVideoUrl) {
        this.finalVideoUrl = finalVideoUrl;
        this.status = "SUCCESS";
    }

    /**
     * 标记合成失败。
     */
    public void markFailed() {
        this.status = "FAILED";
    }
}
