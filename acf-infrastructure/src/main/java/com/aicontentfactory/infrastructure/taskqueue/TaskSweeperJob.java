package com.aicontentfactory.infrastructure.taskqueue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 任务清扫器。
 * 每 60 秒扫描 DB，恢复"僵尸"任务（PENDING 超时或 RUNNING 心跳丢失）。
 * 只在 dev 和 prod 环境启用。
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@Profile({"dev", "prod"})
public class TaskSweeperJob {

    private final TaskJobMapper taskJobMapper;
    private final StringRedisTemplate stringRedisTemplate;

    private static final String QUEUE_KEY_PREFIX = "task:queue:";

    /**
     * 每 60 秒清扫僵尸任务：
     * 1. PENDING 超过 5 分钟 → 重新 LPUSH 到 Redis
     * 2. RUNNING 无心跳超过 2 分钟 → 重新 LPUSH 到 Redis（视为 Worker 已死亡）
     */
    @Scheduled(initialDelay = 30000, fixedDelay = 60000)
    public void sweep() {
        try {
            // 1. PENDING 超过 5 分钟
            LocalDateTime pendingThreshold = LocalDateTime.now().minusMinutes(5);
            List<TaskJobDO> stalePending = taskJobMapper.selectList(
                    new LambdaQueryWrapper<TaskJobDO>()
                            .eq(TaskJobDO::getStatus, "PENDING")
                            .lt(TaskJobDO::getCreateTime, pendingThreshold)
            );

            for (TaskJobDO job : stalePending) {
                try {
                    String queueKey = QUEUE_KEY_PREFIX + job.getTaskType();
                    stringRedisTemplate.opsForList().leftPush(queueKey, String.valueOf(job.getId()));
                    log.warn("Sweeper 重新入队 PENDING 僵尸任务: jobId={}, taskType={}", job.getId(), job.getTaskType());
                } catch (Exception e) {
                    log.error("Sweeper 重新入队失败: jobId={}", job.getId(), e);
                }
            }

            // 2. RUNNING 但 updateTime 长时间未更新（心跳丢失）。数字人视频工作流常超过 2 分钟，避免误恢复仍在执行的长任务。
            LocalDateTime runningThreshold = LocalDateTime.now().minusMinutes(15);
            List<TaskJobDO> staleRunning = taskJobMapper.selectList(
                    new LambdaQueryWrapper<TaskJobDO>()
                            .eq(TaskJobDO::getStatus, "RUNNING")
                            .lt(TaskJobDO::getUpdateTime, runningThreshold)
            );

            for (TaskJobDO job : staleRunning) {
                try {
                    String queueKey = QUEUE_KEY_PREFIX + job.getTaskType();
                    stringRedisTemplate.opsForList().leftPush(queueKey, String.valueOf(job.getId()));

                    // 重置状态为 PENDING
                    TaskJobDO updated = new TaskJobDO();
                    updated.setId(job.getId());
                    updated.setStatus("PENDING");
                    updated.setWorkerId(null);
                    taskJobMapper.updateById(updated);

                    log.warn("Sweeper 恢复无心跳 RUNNING 任务: jobId={}, taskType={}", job.getId(), job.getTaskType());
                } catch (Exception e) {
                    log.error("Sweeper 恢复僵尸 RUNNING 任务失败: jobId={}", job.getId(), e);
                }
            }

            if (!stalePending.isEmpty() || !staleRunning.isEmpty()) {
                log.info("Sweeper 本轮恢复: PENDING僵尸={}, RUNNING僵尸={}", stalePending.size(), staleRunning.size());
            }
        } catch (Exception e) {
            log.error("TaskSweeperJob 扫表异常", e);
        }
    }
}
