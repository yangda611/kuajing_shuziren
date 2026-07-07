package com.aicontentfactory.domain.taskqueue.service;

import com.aicontentfactory.common.result.PageResult;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;

import java.util.List;

/**
 * 任务队列领域服务接口。
 * 职责：将任务入队、标记成功/失败。
 * 实现层负责与 Redis ZSet/List 和 MySQL t_task_job 交互。
 */
public interface TaskQueueService {

    /**
     * 将任务入队。
     * 实现层应在当前 DB 事务提交后将 taskId LPUSH 到 Redis 即时队列。
     */
    void enqueue(TaskJob job);

    /**
     * 标记任务执行成功。
     * 实现层应 UPDATE 数据库状态为 SUCCESS，并可查询 Pipeline 配置决定是否级联下一阶段。
     */
    void markSuccess(Long jobId, String resultJson);

    /**
     * 标记任务执行失败。
     * 实现层应增加 retryCount，若未达 maxRetry 则加入 Redis ZSet 延迟队列，
     * 否则标记为 DEAD。
     */
    void markFailed(Long jobId, String errorMessage);

    List<TaskJob> findByTraceId(String traceId);

    PageResult<TaskJob> findTasks(Long userId, String taskType, String status, int page, int size);
}
