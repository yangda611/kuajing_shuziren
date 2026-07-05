package com.aicontentfactory.application.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录/注册返回结果。
 * 包含用户基本信息和 JWT Token，前端存储 token 后每次请求带在 Authorization 头。
 */
@Data
@AllArgsConstructor
public class LoginResult {
    private Long userId;
    private String phone;
    private String token;
}
