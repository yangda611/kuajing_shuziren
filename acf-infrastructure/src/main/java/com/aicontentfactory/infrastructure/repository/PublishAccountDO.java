package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 发布平台授权账号表 MyBatis-Plus 数据对象。
 */
@Data
@TableName("t_publish_account")
public class PublishAccountDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String platform;
    private String platformAccountId;
    private String accessToken;
    private String refreshToken;
    private LocalDateTime tokenExpireTime;
    private String cookiesJson;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
