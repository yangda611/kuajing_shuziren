package com.aicontentfactory.application.compose;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.avatar.model.AvatarClip;
import com.aicontentfactory.domain.avatar.repository.AvatarClipRepository;
import com.aicontentfactory.domain.compose.model.ComposeWork;
import com.aicontentfactory.domain.compose.repository.ComposeWorkRepository;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 成片合成应用服务。
 * 编排成片合成用例：创建合成作品并入队COMPOSE任务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComposeApplicationService {

    private final ComposeWorkRepository composeWorkRepository;
    private final AvatarClipRepository avatarClipRepository;
    private final TaskQueueService taskQueueService;

    /**
     * 为指定数字人片段生成成片合成作品。
     */
    @Transactional
    public ComposeWork generate(Long avatarClipId, String coverTitle, String coverSubtitle,
                                String subtitleText, String subtitleLanguage,
                                Long bgmMaterialId, String templateCode,
                                Boolean smartClipEnabled) {
        AvatarClip clip = avatarClipRepository.findById(avatarClipId)
                .orElseThrow(() -> new BizException(ErrorCode.CONTENT_DRAFT_NOT_FOUND));

        String traceId = clip.getTraceId();

        // 创建合成作品
        ComposeWork work = ComposeWork.create(traceId, avatarClipId);
        work = composeWorkRepository.save(work);

        // 更新元数据字段（通过重新 save）
        work = ComposeWork.builder()
                .id(work.getId())
                .traceId(work.getTraceId())
                .avatarClipId(work.getAvatarClipId())
                .coverTitle(coverTitle)
                .coverSubtitle(coverSubtitle)
                .subtitleText(subtitleText)
                .subtitleLanguage(subtitleLanguage)
                .bgmMaterialId(bgmMaterialId)
                .templateCode(templateCode)
                .smartClipEnabled(smartClipEnabled != null ? smartClipEnabled : false)
                .finalVideoUrl(work.getFinalVideoUrl())
                .status(work.getStatus())
                .expireTime(work.getExpireTime())
                .build();
        work = composeWorkRepository.save(work);

        // 入队 COMPOSE 任务
        String payloadJson = "{\"composeWorkId\":" + work.getId() + "}";
        TaskJob job = TaskJob.create("COMPOSE", String.valueOf(work.getId()),
                traceId, payloadJson);
        taskQueueService.enqueue(job);

        log.info("成片合成任务已创建并入队: composeWorkId={}, traceId={}, avatarClipId={}",
                work.getId(), traceId, avatarClipId);
        return work;
    }

    /**
     * 按 traceId 查询合成作品列表。
     */
    public List<ComposeWork> getWorksByTraceId(String traceId) {
        return composeWorkRepository.findByTraceId(traceId);
    }
}
