package com.aicontentfactory.interfaces.task.dto;

import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import lombok.Value;

import java.time.LocalDateTime;

@Value(staticConstructor = "of")
public class TaskJobVO {
    Long id;
    Long userId;
    String taskType;
    String bizId;
    String traceId;
    String payloadJson;
    String resultJson;
    String errorMessage;
    String status;
    Integer retryCount;
    Integer maxRetry;
    LocalDateTime nextRetryTime;
    LocalDateTime createTime;
    LocalDateTime updateTime;

    public static TaskJobVO from(TaskJob job) {
        return TaskJobVO.of(
                job.getId(),
                job.getUserId(),
                job.getTaskType(),
                job.getBizId(),
                job.getTraceId(),
                job.getPayloadJson(),
                job.getResultJson(),
                job.getErrorMessage(),
                job.getStatus(),
                job.getRetryCount(),
                job.getMaxRetry(),
                job.getNextRetryTime(),
                job.getCreateTime(),
                job.getUpdateTime()
        );
    }
}
