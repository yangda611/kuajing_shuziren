package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 内容草稿表 MyBatis-Plus 数据对象。
 */
@Data
@TableName("t_content_draft")
public class ContentDraftDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String traceId;
    private String sourceType;
    private String referenceUrl;
    private String videoTitle;
    private String author;
    private String rawText;
    private String rewrittenText;
    private String optimizationPlatform;
    private String legalReviewStatus;
    private String legalReviewComment;
    private String language;
    private Integer wordCount;
    private String pipelineMode;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
