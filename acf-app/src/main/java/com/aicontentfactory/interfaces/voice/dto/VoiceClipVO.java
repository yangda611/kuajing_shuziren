package com.aicontentfactory.interfaces.voice.dto;

import com.aicontentfactory.domain.voice.model.VoiceClip;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * 配音片段视图对象。
 */
@Value(staticConstructor = "of")
public class VoiceClipVO {
    Long id;
    String traceId;
    Long contentDraftId;
    Long voiceProfileId;
    String emotion;
    Double emotionWeight;
    Double speed;
    String language;
    String audioUrl;
    String status;
    LocalDateTime expireTime;

    public static VoiceClipVO from(VoiceClip clip) {
        return VoiceClipVO.of(
                clip.getId(),
                clip.getTraceId(),
                clip.getContentDraftId(),
                clip.getVoiceProfileId(),
                clip.getEmotion(),
                clip.getEmotionWeight(),
                clip.getSpeed(),
                clip.getLanguage(),
                clip.getAudioUrl(),
                clip.getStatus(),
                clip.getExpireTime()
        );
    }
}
