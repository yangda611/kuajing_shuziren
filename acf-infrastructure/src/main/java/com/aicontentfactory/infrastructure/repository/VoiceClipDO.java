package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 配音片段表 MyBatis-Plus 数据对象。
 */
@Data
@TableName("t_voice_clip")
public class VoiceClipDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private Long contentDraftId;
    private Long voiceProfileId;
    private String emotion;
    private Double emotionWeight;
    private Double speed;
    private String language;
    private String audioUrl;
    private String status;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
