package com.aicontentfactory.application.avatar;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import com.aicontentfactory.domain.avatar.model.AvatarClip;
import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import com.aicontentfactory.domain.avatar.repository.AvatarClipRepository;
import com.aicontentfactory.domain.avatar.repository.AvatarProfileRepository;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import com.aicontentfactory.domain.voice.model.VoiceClip;
import com.aicontentfactory.domain.voice.repository.VoiceClipRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 数字人应用服务。
 * 编排数字人视频生成等用例。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AvatarApplicationService {

    private final AvatarProfileRepository avatarProfileRepository;
    private final AvatarClipRepository avatarClipRepository;
    private final VoiceClipRepository voiceClipRepository;
    private final TaskQueueService taskQueueService;
    private final MaterialRepository materialRepository;

    /**
     * 为指定配音片段生成数字人视频。
     */
    @Transactional
    public AvatarClip generate(Long voiceClipId, Long avatarProfileId, Long userId) {
        VoiceClip voiceClip = voiceClipRepository.findById(voiceClipId)
                .orElseThrow(() -> new BizException(ErrorCode.CONTENT_DRAFT_NOT_FOUND));

        AvatarProfile profile = avatarProfileRepository.findById(avatarProfileId)
                .orElseThrow(() -> new BizException(ErrorCode.AVATAR_PROFILE_NOT_FOUND));
        if (!profile.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        String traceId = voiceClip.getTraceId();

        // 创建数字人片段
        AvatarClip clip = AvatarClip.create(traceId, voiceClipId, avatarProfileId);
        clip = avatarClipRepository.save(clip);

        // 入队 AVATAR_GEN 任务
        String payloadJson = "{\"voiceClipId\":" + voiceClipId
                + ",\"avatarProfileId\":" + avatarProfileId + "}";
        TaskJob job = TaskJob.create("AVATAR_GEN", String.valueOf(clip.getId()),
                traceId, payloadJson);
        taskQueueService.enqueue(job);

        log.info("数字人视频任务已创建并入队: clipId={}, traceId={}, voiceClipId={}, avatarProfileId={}",
                clip.getId(), traceId, voiceClipId, avatarProfileId);
        return clip;
    }

    /**
     * 按 traceId 查询数字人片段列表。
     */
    public List<AvatarClip> getClipsByTraceId(String traceId) {
        return avatarClipRepository.findByTraceId(traceId);
    }

    /**
     * 查询用户的数字人形象档案列表。
     */
    public List<AvatarProfile> getProfiles(Long userId) {
        return avatarProfileRepository.findByUserId(userId);
    }

    @Transactional
    public AvatarProfile createProfileFromMaterial(Long userId, Long sourceMaterialId, String name) {
        Material material = materialRepository.findById(sourceMaterialId)
                .orElseThrow(() -> new BizException(ErrorCode.MATERIAL_NOT_FOUND));
        if (!material.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!"IMAGE".equalsIgnoreCase(material.getType())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择图片素材");
        }

        String profileName = (name == null || name.isBlank()) ? "数字人-" + sourceMaterialId : name.trim();
        AvatarProfile profile = AvatarProfile.builder()
                .userId(userId)
                .name(profileName)
                .sourceMaterialId(sourceMaterialId)
                .provider("local")
                .providerAvatarId(material.getUrl())
                .status("READY")
                .build();
        return avatarProfileRepository.save(profile);
    }
}
