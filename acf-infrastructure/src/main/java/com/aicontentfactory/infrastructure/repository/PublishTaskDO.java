package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 发布任务表 MyBatis-Plus 数据对象。
 */
@Data
@TableName("t_publish_task")
public class PublishTaskDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private Long composeWorkId;
    private Long publishAccountId;
    private String publishTitle;
    private String hashtags;
    private String publishMode;
    private String platformPostId;
    private String status;
    private String failReason;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
