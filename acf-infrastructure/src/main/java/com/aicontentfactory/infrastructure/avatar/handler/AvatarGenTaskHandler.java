package com.aicontentfactory.infrastructure.avatar.handler;

import com.aicontentfactory.domain.avatar.model.AvatarClip;
import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import com.aicontentfactory.domain.avatar.repository.AvatarClipRepository;
import com.aicontentfactory.domain.avatar.repository.AvatarProfileRepository;
import com.aicontentfactory.domain.avatar.service.AvatarGenerationProvider;
import com.aicontentfactory.domain.content.model.ContentDraft;
import com.aicontentfactory.domain.content.repository.ContentDraftRepository;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.aicontentfactory.domain.voice.model.VoiceClip;
import com.aicontentfactory.domain.voice.repository.VoiceClipRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 数字人视频生成任务处理器。
 * 处理 AVATAR_GEN 类型任务。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AvatarGenTaskHandler implements TaskHandler {

    private final VoiceClipRepository voiceClipRepository;
    private final AvatarProfileRepository avatarProfileRepository;
    private final AvatarGenerationProvider avatarGenerationProvider;
    private final AvatarClipRepository avatarClipRepository;
    private final ContentDraftRepository contentDraftRepository;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(String taskType) {
        return "AVATAR_GEN".equals(taskType);
    }

    @Override
    @SuppressWarnings("unchecked")
    public String execute(TaskJob job) {
        try {
            Map<String, Object> payload = objectMapper.readValue(job.getPayloadJson(), Map.class);
            Long voiceClipId = Long.valueOf(payload.get("voiceClipId").toString());
            Long avatarProfileId = Long.valueOf(payload.get("avatarProfileId").toString());

            // 获取已有 AvatarClip
            Long clipId = Long.parseLong(job.getBizId());
            AvatarClip clip = avatarClipRepository.findById(clipId)
                    .orElseThrow(() -> new RuntimeException("AvatarClip not found: " + clipId));

            // 获取 VoiceClip 的音频地址
            VoiceClip voiceClip = voiceClipRepository.findById(voiceClipId)
                    .orElseThrow(() -> new RuntimeException("VoiceClip not found: " + voiceClipId));
            String audioUrl = voiceClip.getAudioUrl();
            if (audioUrl == null || audioUrl.isEmpty()) {
                throw new RuntimeException("VoiceClip audio not yet generated: " + voiceClipId);
            }

            // 获取数字人形象档案
            AvatarProfile profile = avatarProfileRepository.findById(avatarProfileId)
                    .orElseThrow(() -> new RuntimeException("AvatarProfile not found: " + avatarProfileId));

            // 获取 VoiceClip 对应的 ContentDraft 文本内容
            // 长文本需要分段生成多个短视频，Provider 内部根据文本长度自动决定分段策略
            ContentDraft contentDraft = contentDraftRepository.findById(voiceClip.getContentDraftId())
                    .orElse(null);
            String textForAvatar = contentDraft != null ?
                    (contentDraft.getRewrittenText() != null ? contentDraft.getRewrittenText() : contentDraft.getRawText()) : "";

            // 调用数字人视频生成（含文本内容用于分段判断）
            String videoUrl = avatarGenerationProvider.generateAvatar(
                    String.valueOf(profile.getId()), audioUrl, textForAvatar);

            // 更新 AvatarClip
            // videoUrl 可能是多段视频的逗号分隔列表（如 "url1,url2,url3"）
            clip.setVideoUrl(videoUrl);
            avatarClipRepository.save(clip);

            log.info("数字人视频生成完成: clipId={}, traceId={}, voiceClipId={}, avatarProfileId={}",
                    clip.getId(), clip.getTraceId(), voiceClipId, avatarProfileId);
            return "{\"clipId\":" + clip.getId() + ",\"videoUrl\":\"" + videoUrl + "\"}";
        } catch (Exception e) {
            log.error("数字人视频生成失败: jobId={}", job.getId(), e);
            throw new RuntimeException(e);
        }
    }
}
