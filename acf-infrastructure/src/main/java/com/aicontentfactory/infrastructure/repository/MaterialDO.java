package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 素材表 MyBatis-Plus 数据对象。
 */
@Data
@TableName("t_material")
public class MaterialDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long ownerUserId;
    private String type;
    private String scope;
    private String category;
    private String displayName;
    private String url;
    private String storageKey;
    private String bucket;
    private Long sizeBytes;
    private String etag;
    private String mimeType;
    private String thumbnailUrl;
    private String status;
    private Integer sortOrder;
    private String tags;
    private Integer durationSeconds;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
