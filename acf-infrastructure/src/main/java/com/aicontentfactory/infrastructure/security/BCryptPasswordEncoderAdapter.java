package com.aicontentfactory.infrastructure.security;

import com.aicontentfactory.domain.user.service.PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * BCrypt 密码编码器适配器。
 * 将 Spring Security 的 BCryptPasswordEncoder 适配为领域层的 PasswordEncoder 接口。
 * 为什么用适配器模式？——领域层定义了 PasswordEncoder 接口不依赖 Spring，
 * 基础设施层负责把具体的 BCrypt 实现注入到应用层。
 */
@Component
public class BCryptPasswordEncoderAdapter implements PasswordEncoder {

    private final BCryptPasswordEncoder delegate = new BCryptPasswordEncoder();

    @Override
    public String encode(String rawPassword) {
        return delegate.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String encodedPassword) {
        return delegate.matches(rawPassword, encodedPassword);
    }
}
