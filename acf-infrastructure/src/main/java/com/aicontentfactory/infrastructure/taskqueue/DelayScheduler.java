package com.aicontentfactory.infrastructure.taskqueue;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * 延迟任务调度器。
 * 每秒从 Redis ZSet 扫描已到期的延迟任务，LPUSH 到即时队列。
 * 只在 dev 和 prod 环境启用。
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@Profile({"dev", "prod"})
public class DelayScheduler {

    private final StringRedisTemplate stringRedisTemplate;

    private static final String DELAY_KEY_PREFIX = "task:delay:";
    private static final String QUEUE_KEY_PREFIX = "task:queue:";

    /**
     * 每秒扫描延迟队列。
     * ZRANGEBYSCORE task:delay:{type} 0 NOW，将到期任务 LPUSH 到即时队列并从 ZSet 移除。
     */
    @Scheduled(fixedDelay = 1000)
    public void pollDelayQueue() {
        for (String taskType : new String[]{"CONTENT_REWRITE", "LEGAL_REVIEW", "VOICE_GEN", "AVATAR_GEN", "COMPOSE", "PUBLISH"}) {
            try {
                String delayKey = DELAY_KEY_PREFIX + taskType;
                long now = System.currentTimeMillis();

                Set<String> expiredJobs = stringRedisTemplate.opsForZSet()
                        .rangeByScore(delayKey, 0, now);

                if (expiredJobs != null && !expiredJobs.isEmpty()) {
                    String queueKey = QUEUE_KEY_PREFIX + taskType;
                    for (String jobId : expiredJobs) {
                        stringRedisTemplate.opsForList().leftPush(queueKey, jobId);
                        stringRedisTemplate.opsForZSet().remove(delayKey, jobId);
                    }
                    log.debug("DelayScheduler 将 {} 个到期任务移入即时队列: taskType={}", expiredJobs.size(), taskType);
                }
            } catch (Exception e) {
                log.error("DelayScheduler 扫描延迟队列异常: taskType={}", taskType, e);
            }
        }
    }
}
