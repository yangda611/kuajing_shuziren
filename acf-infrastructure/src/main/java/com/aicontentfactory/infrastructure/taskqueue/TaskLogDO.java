package com.aicontentfactory.infrastructure.taskqueue;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_task_log")
public class TaskLogDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Integer attemptNo;
    private String result;
    private String errorMessage;
    private Integer costMs;
    private LocalDateTime createTime;
}
