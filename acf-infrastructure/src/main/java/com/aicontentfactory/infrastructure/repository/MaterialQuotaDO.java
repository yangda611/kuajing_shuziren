package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_material_quota")
public class MaterialQuotaDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Integer avatarVideoLimit;
    private Integer audioLimit;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
