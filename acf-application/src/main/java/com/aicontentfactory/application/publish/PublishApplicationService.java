package com.aicontentfactory.application.publish;

import com.aicontentfactory.common.enums.PlatformType;
import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.compose.model.ComposeWork;
import com.aicontentfactory.domain.compose.repository.ComposeWorkRepository;
import com.aicontentfactory.domain.publish.model.PublishAccount;
import com.aicontentfactory.domain.publish.model.PublishTask;
import com.aicontentfactory.domain.publish.repository.PublishAccountRepository;
import com.aicontentfactory.domain.publish.repository.PublishTaskRepository;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 发布应用服务。
 * 编排发布用例：绑定/解绑平台账号、创建发布任务并入队 PUBLISH 任务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PublishApplicationService {

    private final PublishAccountRepository publishAccountRepository;
    private final PublishTaskRepository publishTaskRepository;
    private final ComposeWorkRepository composeWorkRepository;
    private final TaskQueueService taskQueueService;

    /**
     * 查询用户已绑定的平台账号。
     */
    public List<PublishAccount> getAccounts(Long userId) {
        return publishAccountRepository.findByUserId(userId);
    }

    /**
     * 绑定新的平台账号。
     */
    @Transactional
    public PublishAccount bindAccount(Long userId, PlatformType platform, String platformAccountId) {
        // 检查是否已绑定同一个平台账号
        publishAccountRepository.findByUserIdAndPlatform(userId, platform)
                .ifPresent(existing -> {
                    throw new BizException(ErrorCode.PARAM_INVALID,
                            "该平台已绑定账号: " + platform.getDisplayName());
                });

        PublishAccount account = PublishAccount.create(userId, platform, platformAccountId);
        account = publishAccountRepository.save(account);
        log.info("平台账号绑定成功: userId={}, platform={}, platformAccountId={}, accountId={}",
                userId, platform.getCode(), platformAccountId, account.getId());
        return account;
    }

    /**
     * 解绑平台账号。
     */
    @Transactional
    public void unbindAccount(Long userId, Long accountId) {
        PublishAccount account = publishAccountRepository.findById(accountId)
                .orElseThrow(() -> new BizException(ErrorCode.PUBLISH_ACCOUNT_NOT_BOUND));

        if (!account.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        account.markRevoked();
        publishAccountRepository.save(account);
        log.info("平台账号已解绑: userId={}, accountId={}, platform={}",
                userId, accountId, account.getPlatform().getCode());
    }

    /**
     * 导入浏览器 Cookie。
     * Cookie 用于浏览器自动化发布，无需平台 OAuth API。
     */
    @Transactional
    public PublishAccount importCookies(Long userId, Long accountId, String cookiesJson) {
        PublishAccount account = publishAccountRepository.findById(accountId)
                .orElseThrow(() -> new BizException(ErrorCode.PUBLISH_ACCOUNT_NOT_BOUND));

        if (!account.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        account.setCookiesJson(cookiesJson);
        account = publishAccountRepository.save(account);
        log.info("Cookie 已导入: userId={}, accountId={}, platform={}",
                userId, accountId, account.getPlatform().getCode());
        return account;
    }

    /**
     * 创建发布任务。
     */
    @Transactional
    public List<PublishTask> createTasks(Long userId, Long composeWorkId, String publishTitle,
                                         String hashtags, String publishMode,
                                         List<Long> platformAccountIds) {
        // 获取合成作品
        ComposeWork work = composeWorkRepository.findById(composeWorkId)
                .orElseThrow(() -> new BizException(ErrorCode.COMPOSE_WORK_NOT_FOUND));

        List<PublishTask> tasks = new ArrayList<>();

        for (Long accountId : platformAccountIds) {
            PublishAccount account = publishAccountRepository.findById(accountId)
                    .orElseThrow(() -> new BizException(ErrorCode.PUBLISH_ACCOUNT_NOT_BOUND));

            if (!account.getUserId().equals(userId)) {
                throw new BizException(ErrorCode.FORBIDDEN,
                        "发布账号不属于当前用户: " + accountId);
            }

            // 创建发布任务
            PublishTask task = PublishTask.create(work.getTraceId(), composeWorkId,
                    accountId, publishTitle, hashtags, publishMode);
            task = publishTaskRepository.save(task);

            // 入队 PUBLISH 任务
            String payloadJson = "{\"publishTaskId\":" + task.getId() + "}";
            TaskJob job = TaskJob.create("PUBLISH", String.valueOf(task.getId()),
                    task.getTraceId(), payloadJson);
            taskQueueService.enqueue(job);

            tasks.add(task);
            log.info("发布任务已创建并入队: publishTaskId={}, composeWorkId={}, platform={}, traceId={}",
                    task.getId(), composeWorkId, account.getPlatform().getCode(), task.getTraceId());
        }

        return tasks;
    }

    /**
     * 按 traceId 查询发布任务。
     */
    public List<PublishTask> getTasksByTraceId(String traceId) {
        return publishTaskRepository.findByTraceId(traceId);
    }
}
