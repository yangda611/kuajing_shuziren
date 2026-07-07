package com.aicontentfactory.infrastructure.taskqueue;

import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 任务 Worker。
 * 对每种 taskType 启动一个 BRPOP 线程，从 Redis List 消费任务。
 * 只在 dev 和 prod 环境启用。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Profile({"dev", "prod"})
public class TaskWorker {

    private final StringRedisTemplate stringRedisTemplate;
    private final TaskQueueServiceImpl taskQueueService;
    private final List<TaskHandler> handlers;

    @Value("${APP_ROLE:worker}")
    private String appRole;

    private final ExecutorService executor = Executors.newFixedThreadPool(
            Runtime.getRuntime().availableProcessors() * 2,
            r -> {
                Thread t = new Thread(r, "task-executor");
                t.setDaemon(true);
                return t;
            });
    private final Map<String, Boolean> runningFlags = new ConcurrentHashMap<>();

    private static final String QUEUE_KEY_PREFIX = "task:queue:";
    private static final long POLL_INTERVAL_MS = 500;

    private Map<String, TaskHandler> handlerMap;

    @PostConstruct
    public void init() {
        if (!"worker".equalsIgnoreCase(appRole)) {
            log.info("TaskWorker skipped because APP_ROLE={}", appRole);
            return;
        }

        // Build map keyed by taskType, using supports() matching
        Map<String, TaskHandler> map = new ConcurrentHashMap<>();
        for (TaskHandler handler : handlers) {
            for (String type : new String[]{"CONTENT_REWRITE", "LEGAL_REVIEW", "VOICE_GEN", "AVATAR_GEN", "COMPOSE", "PUBLISH"}) {
                if (handler.supports(type)) {
                    map.putIfAbsent(type, handler);
                }
            }
        }
        this.handlerMap = map;

        // Start a poll loop for each registered task type
        for (String taskType : handlerMap.keySet()) {
            startWorkerLoop(taskType);
        }

        log.info("TaskWorker 已启动，监听类型: {}", handlerMap.keySet());
    }

    private void startWorkerLoop(String taskType) {
        runningFlags.put(taskType, true);
        Thread thread = new Thread(() -> {
            String queueKey = QUEUE_KEY_PREFIX + taskType;
            String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);
            log.info("Worker 线程启动: taskType={}, workerId={}", taskType, workerId);

            while (Boolean.TRUE.equals(runningFlags.get(taskType))) {
                try {
                    // RPOP 非阻塞弹出；无任务时轮询等待
                    String jobIdStr = stringRedisTemplate.opsForList().rightPop(queueKey);
                    if (jobIdStr == null) {
                        Thread.sleep(POLL_INTERVAL_MS);
                        continue;
                    }

                    Long jobId = Long.parseLong(jobIdStr);
                    executor.submit(() -> processJob(jobId, taskType, workerId));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    log.error("Worker 消费异常: taskType={}", taskType, e);
                }
            }
            log.info("Worker 线程停止: taskType={}", taskType);
        }, "task-worker-" + taskType);

        thread.setDaemon(true);
        thread.start();
    }

    private void processJob(Long jobId, String taskType, String workerId) {
        try {
            // 1. 查询任务以获取当前版本号
            TaskJob job = taskQueueService.findById(jobId);
            if (job == null) {
                log.warn("任务不存在: jobId={}", jobId);
                return;
            }

            // 2. CAS 抢占：SET status=RUNNING WHERE status=PENDING AND version=N
            boolean claimed = taskQueueService.tryClaim(jobId, job.getVersion(), workerId);
            if (!claimed) {
                log.debug("任务已被其他 Worker 抢占: jobId={}", jobId);
                return;
            }

            log.info("任务开始执行: jobId={}, taskType={}, workerId={}", jobId, taskType, workerId);

            // 3. 查找 handler 并执行
            TaskHandler handler = handlerMap.get(taskType);
            if (handler == null) {
                log.error("未找到支持 taskType={} 的 Handler", taskType);
                taskQueueService.markFailed(jobId, "No handler registered for taskType: " + taskType);
                return;
            }

            long startMs = System.currentTimeMillis();
            try {
                String resultJson = handler.execute(
                        TaskJob.builder()
                                .id(jobId)
                                .taskType(taskType)
                                .bizId(job.getBizId())
                                .traceId(job.getTraceId())
                                .payloadJson(job.getPayloadJson())
                                .build()
                );
                long costMs = System.currentTimeMillis() - startMs;
                log.info("任务执行成功: jobId={}, costMs={}", jobId, costMs);
                taskQueueService.markSuccess(jobId, resultJson);
            } catch (Exception e) {
                long costMs = System.currentTimeMillis() - startMs;
                log.error("任务执行失败: jobId={}, costMs={}, error={}", jobId, costMs, e.getMessage(), e);
                taskQueueService.markFailed(jobId, e.getMessage());
            }
        } catch (Exception e) {
            log.error("任务处理异常: jobId={}", jobId, e);
        }
    }

    @PreDestroy
    public void destroy() {
        runningFlags.replaceAll((k, v) -> false);
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
