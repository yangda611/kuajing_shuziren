package com.aicontentfactory.infrastructure.taskqueue;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_task_job")
public class TaskJobDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskType;
    private String bizId;
    private Long userId;
    private String traceId;
    private String payloadJson;
    private String resultJson;
    private String errorMessage;
    private String status;
    private Integer priority;
    private Integer retryCount;
    private Integer maxRetry;
    private LocalDateTime nextRetryTime;
    private String workerId;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
