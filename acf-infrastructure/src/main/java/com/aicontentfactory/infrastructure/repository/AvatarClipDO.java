package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 数字人口播片段表 MyBatis-Plus 数据对象。
 */
@Data
@TableName("t_avatar_clip")
public class AvatarClipDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private Long voiceClipId;
    private Long avatarProfileId;
    private String videoUrl;
    private String status;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
