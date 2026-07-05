package com.aicontentfactory.domain.user.service;

/**
 * 密码编码器领域接口。
 * 放在领域层而非基础设施层的原因是：密码比对规则（matches）是核心业务规则，
 * 不能因为"用BCrypt实现"就把接口放到基础设施层。实现类（BCryptPasswordEncoder）在基础设施层。
 */
public interface PasswordEncoder {
    String encode(String rawPassword);
    boolean matches(String rawPassword, String encodedPassword);
}
