package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 声音克隆音色档案表 MyBatis-Plus 数据对象。
 */
@Data
@TableName("t_voice_profile")
public class VoiceProfileDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String name;
    private Long sourceMaterialId;
    private String supportedLanguages;
    private String provider;
    private String providerVoiceId;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
