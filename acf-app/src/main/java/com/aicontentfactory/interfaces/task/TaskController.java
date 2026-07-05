package com.aicontentfactory.interfaces.task;

import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.infrastructure.taskqueue.TaskQueueServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 任务追踪接口。
 * 按 traceId 查询流水线上所有任务及其状态。
 */
@RestController
@RequestMapping("/api/task")
@RequiredArgsConstructor
@Profile({"dev", "prod"})
public class TaskController {

    private final TaskQueueServiceImpl taskQueueService;

    /**
     * GET /api/task/trace/{traceId}
     * 查询某条流水线上所有任务的状态。
     */
    @GetMapping("/trace/{traceId}")
    public Result<List<TaskTraceVO>> trace(@PathVariable String traceId) {
        List<TaskJob> jobs = taskQueueService.findByTraceId(traceId);
        List<TaskTraceVO> vos = jobs.stream()
                .map(job -> new TaskTraceVO(
                        job.getId(),
                        job.getTaskType(),
                        job.getBizId(),
                        job.getStatus(),
                        job.getRetryCount(),
                        job.getNextRetryTime()
                ))
                .collect(Collectors.toList());
        return Result.ok(vos);
    }

    /**
     * 任务追踪视图对象。
     */
    public record TaskTraceVO(
            Long id,
            String taskType,
            String bizId,
            String status,
            Integer retryCount,
            java.time.LocalDateTime nextRetryTime
    ) {}
}
