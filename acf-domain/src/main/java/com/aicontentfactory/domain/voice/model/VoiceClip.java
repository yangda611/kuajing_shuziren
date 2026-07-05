package com.aicontentfactory.domain.voice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 配音片段实体。
 * t_voice_clip 表的领域映射。
 */
@Getter
@AllArgsConstructor
@Builder
public class VoiceClip {
    private Long id;
    private String traceId;
    private Long contentDraftId;
    private Long voiceProfileId;
    private String emotion;
    private Double emotionWeight;
    private Double speed;
    private String language;
    private String audioUrl;
    private String status;
    private LocalDateTime expireTime;

    /**
     * 创建配音片段。
     * traceId 用于流水线追踪，contentDraftId 关联内容草稿，voiceProfileId 关联音色档案。
     */
    public static VoiceClip create(String traceId, Long contentDraftId, Long voiceProfileId,
                                    String emotion, Double speed, String language) {
        return VoiceClip.builder()
                .traceId(traceId)
                .contentDraftId(contentDraftId)
                .voiceProfileId(voiceProfileId)
                .emotion(emotion)
                .emotionWeight(1.0)
                .speed(speed != null ? speed : 1.0)
                .language(language)
                .status("PENDING")
                .expireTime(LocalDateTime.now().plusHours(24))
                .build();
    }

    /**
     * 设置生成完成的音频地址。
     */
    public void setAudioUrl(String audioUrl) {
        this.audioUrl = audioUrl;
        this.status = "SUCCESS";
    }

    /**
     * 标记生成失败。
     */
    public void markFailed() {
        this.status = "FAILED";
    }
}
