package com.aicontentfactory.infrastructure.voice.handler;

import com.aicontentfactory.domain.content.model.ContentDraft;
import com.aicontentfactory.domain.content.repository.ContentDraftRepository;
import com.aicontentfactory.domain.content.service.TextGenerationProvider;
import com.aicontentfactory.domain.content.util.LanguageDetector;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import com.aicontentfactory.domain.material.service.MediaStorageService;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.aicontentfactory.domain.voice.model.VoiceClip;
import com.aicontentfactory.domain.voice.model.VoiceProfile;
import com.aicontentfactory.domain.voice.repository.VoiceClipRepository;
import com.aicontentfactory.domain.voice.repository.VoiceProfileRepository;
import com.aicontentfactory.domain.voice.service.VoiceCloneProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Handles voice generation jobs.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VoiceGenTaskHandler implements TaskHandler {

    private final ContentDraftRepository contentDraftRepository;
    private final VoiceProfileRepository voiceProfileRepository;
    private final VoiceCloneProvider voiceCloneProvider;
    private final TextGenerationProvider textGenerationProvider;
    private final VoiceClipRepository voiceClipRepository;
    private final MaterialRepository materialRepository;
    private final MediaStorageService mediaStorageService;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(String taskType) {
        return "VOICE_GEN".equals(taskType);
    }

    @Override
    @SuppressWarnings("unchecked")
    public String execute(TaskJob job) {
        try {
            Map<String, Object> payload = objectMapper.readValue(job.getPayloadJson(), Map.class);
            Long contentDraftId = Long.valueOf(payload.get("contentDraftId").toString());
            Long voiceProfileId = Long.valueOf(payload.get("voiceProfileId").toString());
            String emotion = payload.get("emotion") != null ? payload.get("emotion").toString() : "neutral";
            Double speed = payload.get("speed") != null ? Double.valueOf(payload.get("speed").toString()) : 1.0;
            String language = payload.get("language") != null ? payload.get("language").toString() : "zh";

            Long clipId = Long.parseLong(job.getBizId());
            VoiceClip clip = voiceClipRepository.findById(clipId)
                    .orElseThrow(() -> new RuntimeException("VoiceClip not found: " + clipId));

            ContentDraft draft = contentDraftRepository.findById(contentDraftId)
                    .orElseThrow(() -> new RuntimeException("ContentDraft not found: " + contentDraftId));
            String text = draft.getRewrittenText() != null ? draft.getRewrittenText() : draft.getRawText();
            if (text == null || text.isBlank()) {
                throw new RuntimeException("ContentDraft has no script text: " + contentDraftId);
            }
            String sourceLanguage = LanguageDetector.detect(text, draft.getLanguage());
            String targetLanguage = normalizeLanguage(language, sourceLanguage);
            String synthesisText = text;
            if (!sourceLanguage.equals(targetLanguage)) {
                synthesisText = textGenerationProvider.translate(
                        text,
                        LanguageDetector.label(sourceLanguage),
                        LanguageDetector.label(targetLanguage)
                );
                if (synthesisText == null || synthesisText.isBlank()) {
                    throw new RuntimeException("Translation returned empty text");
                }
            }

            VoiceProfile profile = voiceProfileRepository.findById(voiceProfileId)
                    .orElseThrow(() -> new RuntimeException("VoiceProfile not found: " + voiceProfileId));

            String sourceAudioUrl = resolveSourceAudioUrl(profile);
            String audioUrl = voiceCloneProvider.synthesize(sourceAudioUrl, synthesisText, emotion, speed, targetLanguage);

            clip.setAudioUrl(audioUrl);
            voiceClipRepository.save(clip);

            log.info("Voice generation finished: clipId={}, traceId={}, contentDraftId={}, voiceProfileId={}, sourceLanguage={}, targetLanguage={}, translated={}, audioUrl={}",
                    clip.getId(), clip.getTraceId(), contentDraftId, voiceProfileId,
                    sourceLanguage, targetLanguage, !sourceLanguage.equals(targetLanguage), audioUrl);
            return "{\"clipId\":" + clip.getId() + ",\"audioUrl\":\"" + audioUrl + "\"}";
        } catch (Exception e) {
            log.error("Voice generation failed: jobId={}", job.getId(), e);
            markClipFailed(job);
            throw new RuntimeException(e);
        }
    }

    private void markClipFailed(TaskJob job) {
        try {
            Long clipId = Long.parseLong(job.getBizId());
            voiceClipRepository.findById(clipId).ifPresent(clip -> {
                clip.markFailed();
                voiceClipRepository.save(clip);
            });
        } catch (Exception markException) {
            log.warn("Failed to mark voice clip as FAILED: jobId={}, bizId={}, error={}",
                    job.getId(), job.getBizId(), markException.getMessage(), markException);
        }
    }

    private String resolveSourceAudioUrl(VoiceProfile profile) {
        if (profile.getSourceMaterialId() != null) {
            Material material = materialRepository.findById(profile.getSourceMaterialId())
                    .orElseThrow(() -> new RuntimeException("Audio material not found: " + profile.getSourceMaterialId()));
            if (!"AUDIO".equalsIgnoreCase(material.getType())) {
                throw new RuntimeException("Voice profile source material is not audio: " + profile.getSourceMaterialId());
            }
            return mediaStorageService.temporaryUrl(material.getStorageKey(), material.getUrl());
        }
        if (profile.getProviderVoiceId() != null && !profile.getProviderVoiceId().isBlank()) {
            return profile.getProviderVoiceId();
        }
        throw new RuntimeException("Voice profile has no source audio: " + profile.getId());
    }

    private String normalizeLanguage(String language, String fallback) {
        if (language == null || language.isBlank()) {
            return fallback != null && !fallback.isBlank() ? fallback : "zh";
        }
        String value = language.trim().toLowerCase();
        int separator = value.indexOf('-');
        if (separator > 0) {
            value = value.substring(0, separator);
        }
        return value;
    }
}
