package com.aicontentfactory.domain.taskqueue.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 任务队列聚合根（Aggregate Root）。
 *
 * 映射数据库 t_task_job 表，每一行对应一个异步任务。
 * 支持的任务类型（taskType）：
 *   CONTENT_REWRITE   - AI 文案改写
 *   LEGAL_REVIEW      - 法务审核
 *   VIDEO_COMPOSE     - 视频合成
 *   CONTENT_PUBLISH   - 内容发布到平台
 *
 * 任务生命周期（status 状态流转）：
 *   PENDING  → RUNNING → SUCCESS    (正常完成)
 *   PENDING  → RUNNING → FAILED → RETRYING → RUNNING → SUCCESS  (重试后成功)
 *   PENDING  → RUNNING → FAILED → RETRYING → ... → DEAD          (重试耗尽)
 *
 * 为什么 version 作为乐观锁？
 *   - 任务队列可能被多个 Worker 并发消费
 *   - CAS UPDATE（WHERE version = N, SET version = N+1）保证同一任务只被一个 Worker 抢占
 *   数据库更新条件：WHERE id=? AND status IN ('PENDING','RETRYING') AND version=?
 *   如果 rows 返回值 = 0，说明被其他 Worker 抢走了，当前 Worker 跳过
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TaskJob {

    /** 数据库自增主键 */
    private Long id;
    /** 任务类型（CONTENT_REWRITE / LEGAL_REVIEW / VIDEO_COMPOSE / CONTENT_PUBLISH） */
    private String taskType;
    /** 业务对象 ID（如 contentDraft.id），关联具体业务实体 */
    private String bizId;
    private Long userId;
    /** 全链路追踪 ID，贯穿整个流水线 */
    private String traceId;
    /** 任务负载 JSON（任务执行所需参数，结构由 taskType 决定） */
    private String payloadJson;
    private String resultJson;
    private String errorMessage;
    /**
     * 任务状态：
     *   PENDING  - 待处理（刚入队）
     *   RUNNING  - 执行中（被 Worker 抢占）
     *   SUCCESS  - 执行成功
     *   FAILED   - 本次执行失败（但还有重试次数）
     *   RETRYING - 等待重试（已进入延迟队列）
     *   DEAD     - 重试耗尽，人工介入
     */
    private String status;
    /**
     * 任务优先级（0-10，数字越小优先级越高）。
     * 默认 5 为中等优先级。为什么需要优先级？
     *   - 用户直接触发的法务审核比批量改写更紧急
     *   - 在队列积压时优先处理高优任务，避免用户等待
     */
    private Integer priority;
    /** 已重试次数（初始为 0） */
    private Integer retryCount;
    /** 最大重试次数（默认 3）。为什么不是无限重试？—— 防止死循环任务占满队列 */
    private Integer maxRetry;
    /** 下一次重试时间（RETRYING 状态时，由基础设施层按指数退避计算后设置） */
    private LocalDateTime nextRetryTime;
    /** 执行该任务的 Worker 标识（RUNNING 状态时填充） */
    private String workerId;
    /**
     * 乐观锁版本号。
     * CAS UPDATE: WHERE version = N → SET version = N+1
     * 初始值 0，每次状态变更 +1。
     */
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /**
     * 创建一个新任务（静态工厂方法）。
     *
     * 默认值设定为什么这样？
     *   - priority=5：中等优先级，大多数任务不需要特别紧急
     *   - retryCount=0：新任务尚未失败过
     *   - maxRetry=3：允许 3 次重试——大多数偶发性失败（网络抖动、API 限流）
     *     在 2-3 次重试内能解决，超过则大概率是持续性故障，需人工介入
     *   - version=0：乐观锁初始版本
     *
     * @param taskType 任务类型
     * @param bizId 业务对象 ID
     * @param traceId 全链路追踪 ID
     * @param payloadJson 任务负载 JSON
     * @return PENDING 状态的任务
     */
    public static TaskJob create(String taskType, String bizId, String traceId, String payloadJson) {
        return TaskJob.builder()
                .taskType(taskType)
                .bizId(bizId)
                .traceId(traceId)
                .payloadJson(payloadJson)
                .status("PENDING")
                .priority(5)
                .retryCount(0)
                .maxRetry(3)
                .version(0)
                .build();
    }

    public static TaskJob createForUser(String taskType, String bizId, String traceId, String payloadJson, Long userId) {
        TaskJob job = create(taskType, bizId, traceId, payloadJson);
        job.setUserId(userId);
        return job;
    }

    /**
     * 标记任务为执行中（Worker 抢占任务后调用）。
     *
     * @param workerId 执行该任务的 Worker 标识
     */
    public void markRunning(String workerId) {
        this.status = "RUNNING";
        this.workerId = workerId;
    }

    /** 标记任务执行成功。 */
    public void markSuccess() {
        this.status = "SUCCESS";
    }

    /**
     * 标记任务执行失败，自动处理重试逻辑。
     *
     * 重试策略（指数退避）：
     *   第 1 次失败 → RETRYING, nextRetryTime = now + 2^1 * 60s = 2 分钟后重试
     *   第 2 次失败 → RETRYING, nextRetryTime = now + 2^2 * 60s = 4 分钟后重试
     *   第 3 次失败 → DEAD (retryCount >= maxRetry), 不再重试，需人工介入
     *
     * 为什么不直接在 domain 层计算 nextRetryTime？
     *   - nextRetryTime 的具体值由基础设施层的 Redis ZSet 延迟队列管理
     *   - domain 层只负责状态流转逻辑，不关心具体的时间计算
     *
     * 为什么 DEAD 不自动通知运维？
     *   - 通知机制属于基础设施层关注点
     *   - 未来可通过 TaskSweeperJob 定期扫描 DEAD 状态任务并发送告警
     */
    public void markFailed() {
        this.retryCount = (this.retryCount == null ? 0 : this.retryCount) + 1;
        if (this.retryCount < (this.maxRetry == null ? 3 : this.maxRetry)) {
            this.status = "RETRYING";
            // next_retry_time 由基础设施层的延迟队列计算负责设置
        } else {
            this.status = "DEAD";
        }
    }
}
