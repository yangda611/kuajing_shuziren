package com.aicontentfactory.interfaces.task;

import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.common.result.PageResult;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import com.aicontentfactory.interfaces.task.dto.TaskJobVO;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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

    private final TaskQueueService taskQueueService;
    private final ExecutorService sseExecutor = Executors.newCachedThreadPool(r -> {
        Thread thread = new Thread(r, "task-sse");
        thread.setDaemon(true);
        return thread;
    });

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
                        job.getErrorMessage(),
                        job.getRetryCount(),
                        job.getNextRetryTime()
                ))
                .collect(Collectors.toList());
        return Result.ok(vos);
    }

    @GetMapping("/my")
    public PageResult<TaskJobVO> myTasks(@RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "20") int size,
                                         @RequestParam(required = false) String taskType,
                                         @RequestParam(required = false) String status) {
        PageResult<TaskJob> jobs = taskQueueService.findTasks(currentUserId(), taskType, status, page, size);
        return new PageResult<>(jobs.getTotal(), jobs.getPageNo(), jobs.getPageSize(),
                jobs.getData().stream().map(TaskJobVO::from).toList());
    }

    @GetMapping(value = "/my/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter myTasksStream(@RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int size,
                                    @RequestParam(required = false) String taskType,
                                    @RequestParam(required = false) String status) {
        Long userId = currentUserId();
        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
        sseExecutor.execute(() -> {
            try {
                for (int i = 0; i < 600; i++) {
                    PageResult<TaskJob> jobs = taskQueueService.findTasks(userId, taskType, status, page, size);
                    PageResult<TaskJobVO> payload = new PageResult<>(jobs.getTotal(), jobs.getPageNo(), jobs.getPageSize(),
                            jobs.getData().stream().map(TaskJobVO::from).toList());
                    emitter.send(SseEmitter.event()
                            .name("tasks")
                            .data(payload));
                    Thread.sleep(3000);
                }
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (Long) auth.getPrincipal();
    }

    /**
     * 任务追踪视图对象。
     */
    public record TaskTraceVO(
            Long id,
            String taskType,
            String bizId,
            String status,
            String errorMessage,
            Integer retryCount,
            java.time.LocalDateTime nextRetryTime
    ) {}
}
