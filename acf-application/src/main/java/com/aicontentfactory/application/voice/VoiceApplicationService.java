package com.aicontentfactory.application.voice;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import com.aicontentfactory.domain.content.model.ContentDraft;
import com.aicontentfactory.domain.content.repository.ContentDraftRepository;
import com.aicontentfactory.domain.content.util.LanguageDetector;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import com.aicontentfactory.domain.voice.model.VoiceClip;
import com.aicontentfactory.domain.voice.model.VoiceProfile;
import com.aicontentfactory.domain.voice.repository.VoiceClipRepository;
import com.aicontentfactory.domain.voice.repository.VoiceProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 配音应用服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VoiceApplicationService {

    private final VoiceProfileRepository voiceProfileRepository;
    private final VoiceClipRepository voiceClipRepository;
    private final ContentDraftRepository contentDraftRepository;
    private final TaskQueueService taskQueueService;
    private final MaterialRepository materialRepository;

    @Transactional
    public VoiceClip generate(Long contentDraftId, Long voiceProfileId, String emotion,
                              Double speed, String language, Long userId) {
        ContentDraft draft = contentDraftRepository.findById(contentDraftId)
                .orElseThrow(() -> new BizException(ErrorCode.CONTENT_DRAFT_NOT_FOUND));

        VoiceProfile profile = voiceProfileRepository.findById(voiceProfileId)
                .orElseThrow(() -> new BizException(ErrorCode.VOICE_PROFILE_NOT_FOUND));
        if (!profile.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        String traceId = draft.getTraceId();
        String scriptText = draft.getRewrittenText() != null ? draft.getRewrittenText() : draft.getRawText();
        String detectedLanguage = LanguageDetector.detect(scriptText, draft.getLanguage());
        String actualLanguage = language != null && !language.isBlank()
                ? language
                : detectedLanguage;

        VoiceClip clip = VoiceClip.create(traceId, contentDraftId, voiceProfileId, emotion, speed, actualLanguage);
        clip = voiceClipRepository.save(clip);

        String payloadJson = "{\"contentDraftId\":" + contentDraftId
                + ",\"voiceProfileId\":" + voiceProfileId
                + ",\"emotion\":\"" + (emotion != null ? emotion : "neutral") + "\""
                + ",\"speed\":" + (speed != null ? speed : 1.0)
                + ",\"language\":\"" + actualLanguage + "\"}";
        TaskJob job = TaskJob.create("VOICE_GEN", String.valueOf(clip.getId()),
                traceId, payloadJson);
        taskQueueService.enqueue(job);

        log.info("配音任务已创建并入队: clipId={}, traceId={}, contentDraftId={}, voiceProfileId={}, profileName={}",
                clip.getId(), traceId, contentDraftId, voiceProfileId, profile.getName());
        return clip;
    }

    public List<VoiceClip> getClipsByTraceId(String traceId) {
        return voiceClipRepository.findByTraceId(traceId);
    }

    public List<VoiceProfile> getProfiles(Long userId) {
        return voiceProfileRepository.findByUserId(userId);
    }

    @Transactional
    public VoiceProfile cloneProfile(Long userId, Long sourceMaterialId, String name, String supportedLanguages) {
        Material material = materialRepository.findById(sourceMaterialId)
                .orElseThrow(() -> new BizException(ErrorCode.MATERIAL_NOT_FOUND));
        if (!material.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!"AUDIO".equalsIgnoreCase(material.getType())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择音频素材");
        }

        String cloneName = (name == null || name.isBlank()) ? "音色-" + sourceMaterialId : name.trim();
        String languages = (supportedLanguages == null || supportedLanguages.isBlank()) ? "zh" : supportedLanguages.trim();

        VoiceProfile profile = VoiceProfile.builder()
                .userId(userId)
                .name(cloneName)
                .sourceMaterialId(sourceMaterialId)
                .supportedLanguages(languages)
                .provider("dify")
                .providerVoiceId(resolveStableVoiceReference(material))
                .status("READY")
                .build();

        return voiceProfileRepository.save(profile);
    }

    private String resolveStableVoiceReference(Material material) {
        if (material.getStorageKey() != null && !material.getStorageKey().isBlank()) {
            return material.getStorageKey();
        }
        return material.getUrl();
    }
}
