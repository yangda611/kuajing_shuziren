package com.aicontentfactory.infrastructure.taskqueue;

import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import com.aicontentfactory.common.result.PageResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 内存 Mock 任务队列服务（test 环境使用）。
 * 不依赖 Redis，所有数据在内存中。
 */
@Slf4j
@Service
@Profile("test")
public class MockTaskQueueService implements TaskQueueService {

    private final Map<Long, TaskJob> store = new ConcurrentHashMap<>();
    private final List<Long> queue = new CopyOnWriteArrayList<>();
    private final AtomicLong idGenerator = new AtomicLong(1);

    @Override
    public void enqueue(TaskJob job) {
        long id = idGenerator.getAndIncrement();
        job.setId(id);
        store.put(id, buildCopy(job, id, "PENDING"));
        queue.add(id);
        log.debug("Mock 入队: jobId={}, taskType={}", id, job.getTaskType());
    }

    @Override
    public void markSuccess(Long jobId, String resultJson) {
        TaskJob existing = store.get(jobId);
        if (existing != null) {
            store.put(jobId, buildCopy(existing, jobId, "SUCCESS"));
            log.debug("Mock 标记成功: jobId={}", jobId);
        }
    }

    @Override
    public void markFailed(Long jobId, String errorMessage) {
        TaskJob existing = store.get(jobId);
        if (existing != null) {
            int newRetry = (existing.getRetryCount() == null ? 0 : existing.getRetryCount()) + 1;
            if (newRetry < (existing.getMaxRetry() == null ? 3 : existing.getMaxRetry())) {
                store.put(jobId, buildCopyWithStatus(existing, jobId, "RETRYING", newRetry));
                queue.add(jobId); // re-enqueue for retry
                log.debug("Mock 标记重试: jobId={}, retryCount={}", jobId, newRetry);
            } else {
                store.put(jobId, buildCopyWithStatus(existing, jobId, "DEAD", newRetry));
                log.debug("Mock 标记死信: jobId={}", jobId);
            }
        }
    }

    /**
     * 模拟 Worker 消费：从队列头部取一个任务并标记为 RUNNING。
     */
    public TaskJob tryClaim(String workerId) {
        if (queue.isEmpty()) {
            return null;
        }
        Long jobId = queue.remove(0);
        TaskJob existing = store.get(jobId);
        if (existing == null || (!"PENDING".equals(existing.getStatus()) && !"RETRYING".equals(existing.getStatus()))) {
            return null;
        }
        TaskJob claimed = buildCopy(existing, jobId, "RUNNING");
        store.put(jobId, claimed);
        log.debug("Mock Worker 抢占: jobId={}, workerId={}", jobId, workerId);
        return claimed;
    }

    /**
     * 查看队首任务但不取出。
     */
    public TaskJob peekNext() {
        if (queue.isEmpty()) {
            return null;
        }
        return store.get(queue.get(0));
    }

    /**
     * 按 ID 查询任务。
     */
    public TaskJob findById(Long jobId) {
        return store.get(jobId);
    }

    @Override
    public List<TaskJob> findByTraceId(String traceId) {
        return store.values().stream()
                .filter(job -> traceId != null && traceId.equals(job.getTraceId()))
                .sorted((a, b) -> Long.compare(a.getId(), b.getId()))
                .map(job -> buildCopy(job, job.getId(), job.getStatus()))
                .collect(Collectors.toList());
    }

    @Override
    public PageResult<TaskJob> findTasks(Long userId, String taskType, String status, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        List<TaskJob> filtered = store.values().stream()
                .filter(job -> userId == null || userId.equals(job.getUserId()))
                .filter(job -> taskType == null || taskType.isBlank() || taskType.trim().equalsIgnoreCase(job.getTaskType()))
                .filter(job -> status == null || status.isBlank() || status.trim().equalsIgnoreCase(job.getStatus()))
                .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                .map(job -> buildCopy(job, job.getId(), job.getStatus()))
                .collect(Collectors.toList());
        int from = Math.min((safePage - 1) * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());
        return new PageResult<>(filtered.size(), safePage, safeSize, filtered.subList(from, to));
    }

    /**
     * 获取队列中所有待处理的任务数。
     */
    public int pendingCount() {
        return queue.size();
    }

    /**
     * 清理所有数据，用于测试之间重置。
     */
    public void reset() {
        store.clear();
        queue.clear();
        log.debug("Mock 任务队列已重置");
    }

    private TaskJob buildCopy(TaskJob src, Long id, String status) {
        return TaskJob.builder()
                .id(id)
                .taskType(src.getTaskType())
                .bizId(src.getBizId())
                .userId(src.getUserId())
                .traceId(src.getTraceId())
                .payloadJson(src.getPayloadJson())
                .resultJson(src.getResultJson())
                .errorMessage(src.getErrorMessage())
                .status(status)
                .priority(src.getPriority())
                .retryCount(src.getRetryCount())
                .maxRetry(src.getMaxRetry())
                .nextRetryTime(src.getNextRetryTime())
                .workerId(src.getWorkerId())
                .version(src.getVersion())
                .build();
    }

    private TaskJob buildCopyWithStatus(TaskJob src, Long id, String status, int retryCount) {
        return TaskJob.builder()
                .id(id)
                .taskType(src.getTaskType())
                .bizId(src.getBizId())
                .userId(src.getUserId())
                .traceId(src.getTraceId())
                .payloadJson(src.getPayloadJson())
                .resultJson(src.getResultJson())
                .errorMessage(src.getErrorMessage())
                .status(status)
                .priority(src.getPriority())
                .retryCount(retryCount)
                .maxRetry(src.getMaxRetry())
                .nextRetryTime(src.getNextRetryTime())
                .workerId(src.getWorkerId())
                .version(src.getVersion())
                .build();
    }
}
