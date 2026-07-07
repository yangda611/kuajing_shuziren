package com.aicontentfactory.application.avatar;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.avatar.model.AvatarClip;
import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import com.aicontentfactory.domain.avatar.repository.AvatarClipRepository;
import com.aicontentfactory.domain.avatar.repository.AvatarProfileRepository;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import com.aicontentfactory.domain.voice.model.VoiceClip;
import com.aicontentfactory.domain.voice.repository.VoiceClipRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AvatarApplicationService {

    private static final Long OFFICIAL_USER_ID = 0L;

    private final AvatarProfileRepository avatarProfileRepository;
    private final AvatarClipRepository avatarClipRepository;
    private final VoiceClipRepository voiceClipRepository;
    private final TaskQueueService taskQueueService;
    private final MaterialRepository materialRepository;

    @Transactional
    public AvatarClip generate(Long voiceClipId, Long avatarProfileId, Long userId) {
        VoiceClip voiceClip = voiceClipRepository.findById(voiceClipId)
                .orElseThrow(() -> new BizException(ErrorCode.CONTENT_DRAFT_NOT_FOUND));

        AvatarProfile profile = avatarProfileRepository.findById(avatarProfileId)
                .orElseThrow(() -> new BizException(ErrorCode.AVATAR_PROFILE_NOT_FOUND));
        if (!profile.getUserId().equals(userId) && !OFFICIAL_USER_ID.equals(profile.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        String traceId = voiceClip.getTraceId();
        AvatarClip clip = avatarClipRepository.save(AvatarClip.create(traceId, voiceClipId, avatarProfileId));

        String payloadJson = "{\"voiceClipId\":" + voiceClipId
                + ",\"avatarProfileId\":" + avatarProfileId
                + ",\"userId\":" + userId + "}";
        taskQueueService.enqueue(TaskJob.createForUser("AVATAR_GEN", String.valueOf(clip.getId()), traceId, payloadJson, userId));

        log.info("Avatar generation task created: clipId={}, traceId={}, voiceClipId={}, avatarProfileId={}",
                clip.getId(), traceId, voiceClipId, avatarProfileId);
        return clip;
    }

    public List<AvatarClip> getClipsByTraceId(String traceId) {
        return avatarClipRepository.findByTraceId(traceId);
    }

    public List<AvatarProfile> getProfiles(Long userId) {
        return avatarProfileRepository.findVisible(userId);
    }

    @Transactional
    public AvatarProfile createProfileFromMaterial(Long userId, Long sourceMaterialId, String name) {
        Material material = materialRepository.findById(sourceMaterialId)
                .orElseThrow(() -> new BizException(ErrorCode.MATERIAL_NOT_FOUND));
        if (!material.isOfficial() && !userId.equals(material.getOwnerUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!"VIDEO".equalsIgnoreCase(material.getType())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择视频素材");
        }

        String profileName = (name == null || name.isBlank())
                ? (material.getDisplayName() != null ? material.getDisplayName() : "数字人-" + sourceMaterialId)
                : name.trim();
        return avatarProfileRepository.save(AvatarProfile.builder()
                .userId(userId)
                .name(profileName)
                .sourceMaterialId(sourceMaterialId)
                .provider("material-template")
                .providerAvatarId(material.getStorageKey() != null ? material.getStorageKey() : material.getUrl())
                .status("READY")
                .build());
    }
}
