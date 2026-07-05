package com.aicontentfactory.domain.user.service;

/**
 * Token 提供器领域接口。
 * 放在领域层而非基础设施层的原因是：token 生成是应用层编排注册/登录用例所需的抽象，
 * 不能因为"用JWT实现"就把依赖方向反过来。实现类（JwtUtil）在基础设施层。
 */
public interface TokenProvider {
    String generate(Long userId, String phone);
}
