package com.aicontentfactory.infrastructure.taskqueue;

import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 任务队列服务单元测试。
 * 使用 MockTaskQueueService（内存实现），不依赖 Redis。
 * 覆盖核心流程：PENDING -> RUNNING -> SUCCESS 和 PENDING -> RUNNING -> FAILED -> RETRYING -> DEAD。
 */
class TaskQueueServiceTest {

    private MockTaskQueueService queueService;

    @BeforeEach
    void setUp() {
        queueService = new MockTaskQueueService();
        queueService.reset();
    }

    @Test
    void enqueue_shouldStoreJobAsPending() {
        TaskJob job = createTestJob("CONTENT_REWRITE");
        queueService.enqueue(job);

        assertThat(job.getId()).isNotNull();
        assertThat(job.getId()).isEqualTo(1L);
        assertThat(queueService.pendingCount()).isEqualTo(1);

        TaskJob stored = queueService.findById(job.getId());
        assertThat(stored).isNotNull();
        assertThat(stored.getStatus()).isEqualTo("PENDING");
        assertThat(stored.getTaskType()).isEqualTo("CONTENT_REWRITE");
    }

    @Test
    void worker_shouldClaimAndMarkSuccess() {
        // Given: enqueue a job
        TaskJob job = createTestJob("VOICE_GEN");
        queueService.enqueue(job);

        // When: worker claims it
        TaskJob claimed = queueService.tryClaim("worker-01");
        assertThat(claimed).isNotNull();
        assertThat(claimed.getStatus()).isEqualTo("RUNNING");
        assertThat(queueService.pendingCount()).isEqualTo(0);

        // Then: mark success
        queueService.markSuccess(claimed.getId(), "{\"result\":\"ok\"}");
        TaskJob finalJob = queueService.findById(claimed.getId());
        assertThat(finalJob.getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    void failedJob_shouldRetryExponentially_thenDead() {
        // Given: enqueue a job with maxRetry=1 (fails after 1 retry)
        TaskJob job = TaskJob.builder()
                .taskType("AVATAR_GEN")
                .bizId("biz-123")
                .traceId(UUID.randomUUID().toString())
                .payloadJson("{\"x\":1}")
                .status("PENDING")
                .priority(5)
                .retryCount(0)
                .maxRetry(2)
                .version(0)
                .build();
        queueService.enqueue(job);

        // Worker claims and executes (simulated failure)
        TaskJob claimed1 = queueService.tryClaim("worker-01");
        assertThat(claimed1).isNotNull();
        assertThat(claimed1.getStatus()).isEqualTo("RUNNING");

        // First failure -> RETRYING
        queueService.markFailed(claimed1.getId(), "Network timeout");
        TaskJob afterFail1 = queueService.findById(claimed1.getId());
        assertThat(afterFail1.getStatus()).isEqualTo("RETRYING");
        assertThat(afterFail1.getRetryCount()).isEqualTo(1);
        assertThat(queueService.pendingCount()).isEqualTo(1); // re-enqueued for retry

        // Worker claims retry (simulated failure again)
        TaskJob claimed2 = queueService.tryClaim("worker-02");
        assertThat(claimed2).isNotNull();
        assertThat(claimed2.getStatus()).isEqualTo("RUNNING");

        // Second failure -> max retry reached (2 >= 2), so DEAD
        queueService.markFailed(claimed2.getId(), "Timeout again");
        TaskJob afterFail2 = queueService.findById(claimed2.getId());
        assertThat(afterFail2.getStatus()).isEqualTo("DEAD");
        assertThat(afterFail2.getRetryCount()).isEqualTo(2);
        assertThat(queueService.pendingCount()).isEqualTo(0); // not re-enqueued
    }

    @Test
    void emptyQueue_tryClaimReturnsNull() {
        assertThat(queueService.tryClaim("worker-01")).isNull();
    }

    @Test
    void multipleJobs_shouldMaintainOrder() {
        TaskJob job1 = createTestJob("COMPOSE");
        TaskJob job2 = createTestJob("PUBLISH");
        queueService.enqueue(job1);
        queueService.enqueue(job2);

        assertThat(queueService.pendingCount()).isEqualTo(2);

        TaskJob claimed1 = queueService.tryClaim("worker-01");
        assertThat(claimed1.getTaskType()).isEqualTo("COMPOSE");

        TaskJob claimed2 = queueService.tryClaim("worker-01");
        assertThat(claimed2.getTaskType()).isEqualTo("PUBLISH");

        assertThat(queueService.pendingCount()).isEqualTo(0);
    }

    @Test
    void peekNext_shouldNotRemoveFromQueue() {
        TaskJob job = createTestJob("LEGAL_REVIEW");
        queueService.enqueue(job);

        TaskJob peeked = queueService.peekNext();
        assertThat(peeked).isNotNull();
        assertThat(peeked.getStatus()).isEqualTo("PENDING");
        assertThat(queueService.pendingCount()).isEqualTo(1);
    }

    private TaskJob createTestJob(String taskType) {
        return TaskJob.builder()
                .taskType(taskType)
                .bizId("biz-" + UUID.randomUUID().toString().substring(0, 8))
                .traceId(UUID.randomUUID().toString())
                .payloadJson("{\"test\":true}")
                .status("PENDING")
                .priority(5)
                .retryCount(0)
                .maxRetry(3)
                .version(0)
                .build();
    }
}
