package com.aicontentfactory.infrastructure.avatar.handler;

import com.aicontentfactory.domain.avatar.model.AvatarClip;
import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import com.aicontentfactory.domain.avatar.repository.AvatarClipRepository;
import com.aicontentfactory.domain.avatar.repository.AvatarProfileRepository;
import com.aicontentfactory.domain.avatar.service.AvatarGenerationProvider;
import com.aicontentfactory.domain.content.model.ContentDraft;
import com.aicontentfactory.domain.content.repository.ContentDraftRepository;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import com.aicontentfactory.domain.material.service.MediaStorageService;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.aicontentfactory.domain.voice.model.VoiceClip;
import com.aicontentfactory.domain.voice.repository.VoiceClipRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class AvatarGenTaskHandler implements TaskHandler {

    private final VoiceClipRepository voiceClipRepository;
    private final AvatarProfileRepository avatarProfileRepository;
    private final AvatarGenerationProvider avatarGenerationProvider;
    private final AvatarClipRepository avatarClipRepository;
    private final ContentDraftRepository contentDraftRepository;
    private final MaterialRepository materialRepository;
    private final MediaStorageService mediaStorageService;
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
            Long clipId = Long.parseLong(job.getBizId());

            AvatarClip clip = avatarClipRepository.findById(clipId)
                    .orElseThrow(() -> new RuntimeException("AvatarClip not found: " + clipId));
            VoiceClip voiceClip = voiceClipRepository.findById(voiceClipId)
                    .orElseThrow(() -> new RuntimeException("VoiceClip not found: " + voiceClipId));
            AvatarProfile profile = avatarProfileRepository.findById(avatarProfileId)
                    .orElseThrow(() -> new RuntimeException("AvatarProfile not found: " + avatarProfileId));

            String videoUrl;
            String audioUrl = voiceClip.getAudioUrl();
            if (audioUrl == null || audioUrl.isEmpty()) {
                throw new RuntimeException("VoiceClip audio not yet generated: " + voiceClipId);
            }
            ContentDraft contentDraft = contentDraftRepository.findById(voiceClip.getContentDraftId()).orElse(null);
            String textForAvatar = contentDraft != null
                    ? (contentDraft.getRewrittenText() != null ? contentDraft.getRewrittenText() : contentDraft.getRawText())
                    : "";
            if ("material-template".equalsIgnoreCase(profile.getProvider())) {
                Material material = materialRepository.findById(profile.getSourceMaterialId())
                        .orElseThrow(() -> new RuntimeException("Avatar source material not found: " + profile.getSourceMaterialId()));
                String templateVideoUrl = mediaStorageService.temporaryUrl(material.getStorageKey(), material.getUrl());
                String refImageUrl = resolveOptionalUrl(material.getThumbnailUrl());
                videoUrl = avatarGenerationProvider.generateAvatarFromTemplate(
                        templateVideoUrl, audioUrl, refImageUrl, textForAvatar);
            } else {
                videoUrl = avatarGenerationProvider.generateAvatar(String.valueOf(profile.getId()), audioUrl, textForAvatar);
            }

            clip.setVideoUrl(videoUrl);
            avatarClipRepository.save(clip);
            log.info("Avatar generation finished: clipId={}, traceId={}, voiceClipId={}, avatarProfileId={}",
                    clip.getId(), clip.getTraceId(), voiceClipId, avatarProfileId);
            return objectMapper.writeValueAsString(Map.of(
                    "clipId", clip.getId(),
                    "videoUrl", videoUrl,
                    "expireTime", clip.getExpireTime().toString()
            ));
        } catch (Exception e) {
            log.error("Avatar generation failed: jobId={}", job.getId(), e);
            try {
                Long clipId = Long.parseLong(job.getBizId());
                avatarClipRepository.findById(clipId).ifPresent(clip -> {
                    clip.markFailed();
                    avatarClipRepository.save(clip);
                });
            } catch (Exception markException) {
                log.warn("Avatar clip markFailed skipped: jobId={}, error={}", job.getId(), markException.getMessage());
            }
            throw new RuntimeException(e);
        }
    }

    private String resolveOptionalUrl(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        if (value.startsWith("http://") || value.startsWith("https://") || value.startsWith("/")) {
            return value;
        }
        return mediaStorageService.temporaryUrl(value, value);
    }
}
