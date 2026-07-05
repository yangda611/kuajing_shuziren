package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 成片合成作品表 MyBatis-Plus 数据对象。
 */
@Data
@TableName("t_compose_work")
public class ComposeWorkDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private Long avatarClipId;
    private String coverTitle;
    private String coverSubtitle;
    private String subtitleText;
    private String subtitleLanguage;
    private Long bgmMaterialId;
    private String templateCode;
    private Boolean smartClipEnabled;
    private String finalVideoUrl;
    private String status;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
