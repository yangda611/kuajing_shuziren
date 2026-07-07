package com.aicontentfactory.infrastructure.taskqueue;

import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import com.aicontentfactory.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 任务队列服务实现。
 *
 * 架构设计：MySQL（持久化）+ Redis（实时队列）。
 * 为什么是 MySQL + Redis 双存储？
 *   1. MySQL 是任务状态的唯一事实来源（Source of Truth）
 *      - 任务持久化，服务重启不丢失
 *      - 支持复杂查询：按 traceId 查、按状态查、按时间范围查
 *   2. Redis 提供即时性和并发控制
 *      - List (LPUSH/RPOP) 作为即时队列，Worker 通过 RPOP 实时获取任务
 *      - ZSet 作为延迟队列，按 retryTime 排序，TaskSweeperJob 批量搬迁到 List
 *   3. 两者互补：MySQL 可靠，Redis 快
 *
 * 为什么只在 dev 和 prod 环境启用？
 *   - test 环境无 Redis，使用 MockTaskQueueService 替代
 *   - @Profile({"dev", "prod"}) 确保 test 环境不尝试连接 Redis
 *
 * 为什么使用事务提交后 LPUSH（afterCommit）？
 *   - 如果先 LPUSH 再提交事务，事务回滚后 Redis 中存在无效任务 ID
 *   - afterCommit 保证：只有 MySQL 事务提交成功的任务才进入 Redis 队列
 *   - 如果 afterCommit 中的 LPUSH 失败（Redis 不可用），
 *     任务仍存在于 MySQL，由 TaskSweeperJob 定期扫描恢复
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Profile({"dev", "prod"})
public class TaskQueueServiceImpl implements TaskQueueService {

    private final TaskJobMapper taskJobMapper;
    private final TaskLogMapper taskLogMapper;
    private final StringRedisTemplate stringRedisTemplate;

    /** 指数退避基础秒数：第 N 次重试延迟 = 2^N * 60 秒 */
    private static final long EXPIRE_SECONDS_BASE = 60;
    /** 即时队列 Redis Key 前缀：task:queue:{taskType} */
    private static final String QUEUE_KEY_PREFIX = "task:queue:";
    /** 延迟队列 Redis Key 前缀：task:delay:{taskType} */
    private static final String DELAY_KEY_PREFIX = "task:delay:";

    /**
     * 任务入队。
     *
     * 流程：
     *   1. INSERT 到 MySQL（PENDING 状态）
     *   2. 注册事务提交后回调 → LPUSH 到 Redis 即时队列
     *   3. Worker 通过 RPOP 消费
     *
     * 为什么使用 LPUSH + RPOP 而非 BRPOPLPUSH？
     *   - 简化实现：不需要可靠队列（任务已在 MySQL 中持久化）
     *   - RPOP 失败时 Worker 直接跳过，任务会由 TaskSweeperJob 重新发现
     *   - 避免了 Redis 不可用时 Worker 阻塞问题
     *
     * @param job 任务对象（id 会在 insert 后被自动填充）
     */
    @Override
    public void enqueue(TaskJob job) {
        // 第一步：持久化到 MySQL
        TaskJobDO taskJobDO = toDO(job);
        taskJobDO.setStatus("PENDING");
        taskJobMapper.insert(taskJobDO);
        job.setId(taskJobDO.getId());  // 回填自增 ID

        Long jobId = taskJobDO.getId();
        String taskType = job.getTaskType();

        // 第二步：事务提交后推送到 Redis 即时队列
        // 为什么用 TransactionSynchronization？
        //   - 如果 DB 事务回滚，Redis 中不应有该任务
        //   - afterCommit 保证只在事务成功提交后才推送
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    String queueKey = QUEUE_KEY_PREFIX + taskType;
                    stringRedisTemplate.opsForList().leftPush(queueKey, String.valueOf(jobId));
                    log.debug("任务已入即时队列: jobId={}, taskType={}", jobId, taskType);
                } catch (Exception e) {
                    // Redis 不可用时不阻塞业务流程（任务已在 MySQL 中）
                    // TaskSweeperJob 的定期扫描可作为兜底恢复机制
                    log.error("Redis LPUSH 失败，任务将依赖 TaskSweeperJob 恢复: jobId={}", jobId, e);
                }
            }
        });
    }

    /**
     * 标记任务执行成功。
     *
     * 当前仅更新 MySQL 状态为 SUCCESS。
     * 注意：不会从 Redis 队列中移除任务 ID（因为任务已在 RPOP 时被消费了）。
     *
     * @param jobId 任务 ID
     * @param resultJson 执行结果 JSON（预留字段，当前未使用）
     */
    @Override
    public void markSuccess(Long jobId, String resultJson) {
        TaskJobDO updated = new TaskJobDO();
        updated.setId(jobId);
        updated.setStatus("SUCCESS");
        updated.setResultJson(resultJson);
        updated.setErrorMessage(null);
        taskJobMapper.updateById(updated);
        log.info("任务执行成功: jobId={}", jobId);
    }

    /**
     * 标记任务执行失败，自动处理重试或标记 DEAD。
     *
     * 重试策略（指数退避）：
     *   第 1 次失败 → 延迟 2^1 * 60 = 120 秒后重试
     *   第 2 次失败 → 延迟 2^2 * 60 = 240 秒后重试
     *   第 3 次失败 → DEAD，不再重试
     *
     * 为什么用指数退避而非固定间隔？
     *   - 如果是瞬时故障（网络抖动），1 次重试通常足够
     *   - 如果是上游 API 限流，等久一点更可能成功
     *   - 如果是持续性故障，快速失败并标记 DEAD，不浪费系统资源
     *
     * 延迟队列的实现：Redis ZSet
     *   key = task:delay:{taskType}，score = 重试时间戳（毫秒）
     *   TaskSweeperJob 定期 ZRANGEBYSCORE 获取到期任务 → 移入即时队列
     *
     * @param jobId 任务 ID
     * @param errorMessage 错误描述
     */
    @Override
    public void markFailed(Long jobId, String errorMessage) {
        TaskJobDO current = taskJobMapper.selectById(jobId);
        if (current == null) {
            log.error("markFailed 找不到任务记录: jobId={}", jobId);
            return;
        }

        int newRetryCount = (current.getRetryCount() == null ? 0 : current.getRetryCount()) + 1;
        int maxRetry = current.getMaxRetry() == null ? 3 : current.getMaxRetry();

        if (newRetryCount < maxRetry) {
            // 指数退避延迟：2^N * 60 秒
            long delaySeconds = (long) Math.pow(2, newRetryCount) * EXPIRE_SECONDS_BASE;
            LocalDateTime nextRetry = LocalDateTime.now().plusSeconds(delaySeconds);
            long nextRetryMillis = System.currentTimeMillis() + delaySeconds * 1000;

            // 更新 MySQL 状态为 RETRYING
            TaskJobDO updated = new TaskJobDO();
            updated.setId(jobId);
            updated.setStatus("RETRYING");
            updated.setRetryCount(newRetryCount);
            updated.setNextRetryTime(nextRetry);
            updated.setErrorMessage(errorMessage);
            taskJobMapper.updateById(updated);

            // 加入 Redis ZSet 延迟队列
            // score = 预定重试时间戳，Worker(TaskSweeperJob) 到期后搬迁
            try {
                String delayKey = DELAY_KEY_PREFIX + current.getTaskType();
                stringRedisTemplate.opsForZSet().add(delayKey, String.valueOf(jobId), nextRetryMillis);
                log.info("任务进入延迟队列: jobId={}, retryCount={}, delaySeconds={}", jobId, newRetryCount, delaySeconds);
            } catch (Exception e) {
                log.error("Redis ZADD 失败，任务将依赖 TaskSweeperJob 恢复: jobId={}", jobId, e);
            }
        } else {
            // 达到最大重试次数 → 标记为 DEAD，需要人工介入
            TaskJobDO updated = new TaskJobDO();
            updated.setId(jobId);
            updated.setStatus("DEAD");
            updated.setRetryCount(newRetryCount);
            updated.setErrorMessage(errorMessage);
            taskJobMapper.updateById(updated);
            log.warn("任务达到最大重试次数，标记为 DEAD: jobId={}, retryCount={}, error={}",
                    jobId, newRetryCount, errorMessage);
        }

        // 记录执行日志（每次都记录，便于排查）
        TaskLogDO logDO = new TaskLogDO();
        logDO.setTaskId(jobId);
        logDO.setAttemptNo(newRetryCount);
        logDO.setResult("FAILED");
        logDO.setErrorMessage(errorMessage);
        logDO.setCreateTime(LocalDateTime.now());
        taskLogMapper.insert(logDO);
    }

    /**
     * CAS UPDATE 抢占任务（乐观锁）。
     *
     * SQL 逻辑：
     *   UPDATE t_task_job
     *   SET status = 'RUNNING', worker_id = ?, version = version + 1
     *   WHERE id = ? AND status IN ('PENDING', 'RETRYING') AND version = ?
     *
     * 返回值含义：
     *   rows > 0 → 抢占成功（当前 Worker 获得了此任务的处理权）
     *   rows = 0 → 抢占失败（被其他 Worker 抢走了，或状态已变化）
     *
     * 为什么需要乐观锁？
     *   - 多 Worker 并发场景下，必须保证同一个任务最多被一个 Worker 执行
     *   - 乐观锁（CAS）比悲观锁（SELECT FOR UPDATE）性能更好，不阻塞读
     *   - version 字段既作为乐观锁，又记录了任务的变更次数
     *
     * @param jobId 任务 ID
     * @param expectedVersion 预期的 version 值
     * @param workerId Worker 标识
     * @return true 抢占成功，false 抢占失败
     */
    public boolean tryClaim(Long jobId, int expectedVersion, String workerId) {
        LambdaUpdateWrapper<TaskJobDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(TaskJobDO::getId, jobId)
                .in(TaskJobDO::getStatus, "PENDING", "RETRYING")
                .eq(TaskJobDO::getVersion, expectedVersion);

        TaskJobDO updated = new TaskJobDO();
        updated.setId(jobId);
        updated.setStatus("RUNNING");
        updated.setWorkerId(workerId);
        updated.setVersion(expectedVersion + 1);

        int rows = taskJobMapper.update(updated, wrapper);
        return rows > 0;
    }

    /**
     * 按 traceId 查询所有关联任务（流水线追踪）。
     *
     * @param traceId 全链路追踪 ID
     * @return 关联的任务列表（按 ID 升序，反映执行顺序）
     */
    @Override
    public List<TaskJob> findByTraceId(String traceId) {
        LambdaQueryWrapper<TaskJobDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TaskJobDO::getTraceId, traceId)
                .orderByAsc(TaskJobDO::getId);
        List<TaskJobDO> list = taskJobMapper.selectList(wrapper);
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public PageResult<TaskJob> findTasks(Long userId, String taskType, String status, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        LambdaQueryWrapper<TaskJobDO> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(TaskJobDO::getUserId, userId);
        }
        if (taskType != null && !taskType.isBlank()) {
            wrapper.eq(TaskJobDO::getTaskType, taskType.trim().toUpperCase());
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(TaskJobDO::getStatus, status.trim().toUpperCase());
        }
        wrapper.orderByDesc(TaskJobDO::getId);
        Page<TaskJobDO> result = taskJobMapper.selectPage(Page.of(safePage, safeSize), wrapper);
        return new PageResult<>(result.getTotal(), safePage, safeSize,
                result.getRecords().stream().map(this::toDomain).collect(Collectors.toList()));
    }

    /**
     * 按 ID 查询单条任务。
     *
     * @param jobId 任务 ID
     * @return 任务对象，不存在返回 null
     */
    public TaskJob findById(Long jobId) {
        TaskJobDO taskJobDO = taskJobMapper.selectById(jobId);
        return taskJobDO != null ? toDomain(taskJobDO) : null;
    }

    // ==================== DO ↔ Domain 转换 ====================

    /** Domain → DO 转换 */
    private TaskJobDO toDO(TaskJob job) {
        TaskJobDO d = new TaskJobDO();
        d.setId(job.getId());
        d.setTaskType(job.getTaskType());
        d.setBizId(job.getBizId());
        d.setUserId(job.getUserId());
        d.setTraceId(job.getTraceId());
        d.setPayloadJson(job.getPayloadJson());
        d.setResultJson(job.getResultJson());
        d.setErrorMessage(job.getErrorMessage());
        d.setStatus(job.getStatus());
        d.setPriority(job.getPriority());
        d.setRetryCount(job.getRetryCount());
        d.setMaxRetry(job.getMaxRetry());
        d.setNextRetryTime(job.getNextRetryTime());
        d.setWorkerId(job.getWorkerId());
        d.setVersion(job.getVersion());
        return d;
    }

    /** DO → Domain 转换 */
    private TaskJob toDomain(TaskJobDO d) {
        return TaskJob.builder()
                .id(d.getId())
                .taskType(d.getTaskType())
                .bizId(d.getBizId())
                .userId(d.getUserId())
                .traceId(d.getTraceId())
                .payloadJson(d.getPayloadJson())
                .resultJson(d.getResultJson())
                .errorMessage(d.getErrorMessage())
                .status(d.getStatus())
                .priority(d.getPriority())
                .retryCount(d.getRetryCount())
                .maxRetry(d.getMaxRetry())
                .nextRetryTime(d.getNextRetryTime())
                .workerId(d.getWorkerId())
                .version(d.getVersion())
                .createTime(d.getCreateTime())
                .updateTime(d.getUpdateTime())
                .build();
    }
}
