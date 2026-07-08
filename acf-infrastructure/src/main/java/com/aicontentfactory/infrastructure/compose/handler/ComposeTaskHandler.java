package com.aicontentfactory.infrastructure.compose.handler;

import com.aicontentfactory.domain.avatar.model.AvatarClip;
import com.aicontentfactory.domain.avatar.repository.AvatarClipRepository;
import com.aicontentfactory.domain.compose.model.ComposeWork;
import com.aicontentfactory.domain.compose.repository.ComposeWorkRepository;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.aicontentfactory.infrastructure.compose.VideoComposeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 成片合成任务处理器。
 * 处理 COMPOSE 类型任务。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ComposeTaskHandler implements TaskHandler {

    private final ComposeWorkRepository composeWorkRepository;
    private final AvatarClipRepository avatarClipRepository;
    private final VideoComposeService videoComposeService;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(String taskType) {
        return "COMPOSE".equals(taskType);
    }

    @Override
    @SuppressWarnings("unchecked")
    public String execute(TaskJob job) {
        try {
            Map<String, Object> payload = objectMapper.readValue(job.getPayloadJson(), Map.class);
            Long composeWorkId = Long.valueOf(payload.get("composeWorkId").toString());

            // 获取已有 ComposeWork
            ComposeWork work = composeWorkRepository.findById(composeWorkId)
                    .orElseThrow(() -> new RuntimeException("ComposeWork not found: " + composeWorkId));

            // 获取 AvatarClip 的视频地址
            AvatarClip clip = avatarClipRepository.findById(work.getAvatarClipId())
                    .orElseThrow(() -> new RuntimeException("AvatarClip not found: " + work.getAvatarClipId()));
            String videoUrl = clip.getVideoUrl();
            if (videoUrl == null || videoUrl.isEmpty()) {
                throw new RuntimeException("AvatarClip video not yet generated: " + work.getAvatarClipId());
            }

            // 调用视频合成
            String finalVideoUrl = videoComposeService.compose(
                    videoUrl,
                    work.getSubtitleText(),
                    work.getSubtitleLanguage() != null ? work.getSubtitleLanguage() : "zh",
                    work.getBgmMaterialId(),
                    work.getTemplateCode(),
                    work.getSmartClipEnabled() != null && work.getSmartClipEnabled()
            );

            // 更新 ComposeWork
            work.setFinalVideoUrl(finalVideoUrl);
            composeWorkRepository.save(work);

            log.info("成片合成完成: composeWorkId={}, traceId={}, avatarClipId={}, finalVideoUrl={}",
                    work.getId(), work.getTraceId(), work.getAvatarClipId(), finalVideoUrl);
            return objectMapper.writeValueAsString(Map.of(
                    "composeWorkId", work.getId(),
                    "finalVideoUrl", finalVideoUrl,
                    "expireTime", work.getExpireTime().toString()
            ));
        } catch (Exception e) {
            log.error("成片合成失败: jobId={}", job.getId(), e);
            throw new RuntimeException(e);
        }
    }
}
