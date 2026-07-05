package com.aicontentfactory.infrastructure.publish.handler;

import com.aicontentfactory.domain.compose.model.ComposeWork;
import com.aicontentfactory.domain.compose.repository.ComposeWorkRepository;
import com.aicontentfactory.domain.publish.model.PublishAccount;
import com.aicontentfactory.domain.publish.model.PublishTask;
import com.aicontentfactory.domain.publish.repository.PublishAccountRepository;
import com.aicontentfactory.domain.publish.repository.PublishTaskRepository;
import com.aicontentfactory.domain.publish.service.PublishPlatformAdapter;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.aicontentfactory.infrastructure.publish.PublishAdapterFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 发布任务处理器。
 * 处理 PUBLISH 类型任务。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PublishTaskHandler implements TaskHandler {

    private final PublishTaskRepository publishTaskRepository;
    private final PublishAccountRepository publishAccountRepository;
    private final ComposeWorkRepository composeWorkRepository;
    private final PublishAdapterFactory publishAdapterFactory;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(String taskType) {
        return "PUBLISH".equals(taskType);
    }

    @Override
    @SuppressWarnings("unchecked")
    public String execute(TaskJob job) {
        try {
            Map<String, Object> payload = objectMapper.readValue(job.getPayloadJson(), Map.class);
            Long publishTaskId = Long.valueOf(payload.get("publishTaskId").toString());

            // 获取发布任务
            PublishTask task = publishTaskRepository.findById(publishTaskId)
                    .orElseThrow(() -> new RuntimeException("PublishTask not found: " + publishTaskId));

            // 获取发布账号
            PublishAccount account = publishAccountRepository.findById(task.getPublishAccountId())
                    .orElseThrow(() -> new RuntimeException("PublishAccount not found: " + task.getPublishAccountId()));

            // 获取合成作品（用于 finalVideoUrl）
            ComposeWork work = composeWorkRepository.findById(task.getComposeWorkId())
                    .orElseThrow(() -> new RuntimeException("ComposeWork not found: " + task.getComposeWorkId()));
            String videoUrl = work.getFinalVideoUrl();
            if (videoUrl == null || videoUrl.isEmpty()) {
                throw new RuntimeException("ComposeWork finalVideoUrl not yet generated: " + task.getComposeWorkId());
            }

            // 获取平台适配器
            PublishPlatformAdapter adapter = publishAdapterFactory.getAdapter(account.getPlatform());

            // 调用平台发布
            String title = task.getPublishTitle() != null ? task.getPublishTitle() : work.getCoverTitle();
            String platformPostId = adapter.publish(account, videoUrl,
                    title, task.getHashtags());

            // 更新发布任务状态
            task.markSuccess(platformPostId);
            publishTaskRepository.save(task);

            log.info("发布完成: publishTaskId={}, traceId={}, platform={}, platformPostId={}",
                    task.getId(), task.getTraceId(), account.getPlatform().getCode(), platformPostId);
            return "{\"publishTaskId\":" + task.getId() + ",\"platformPostId\":\"" + platformPostId + "\"}";
        } catch (Exception e) {
            log.error("发布失败: jobId={}", job.getId(), e);
            throw new RuntimeException(e);
        }
    }
}
