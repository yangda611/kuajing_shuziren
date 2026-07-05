package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("t_membership")
public class MembershipDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private LocalDateTime expireTime;
    private Integer status;
    private LocalDateTime updateTime;
}
