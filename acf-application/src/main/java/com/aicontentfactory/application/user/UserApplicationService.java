package com.aicontentfactory.application.user;

import com.aicontentfactory.application.user.dto.LoginResult;
import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.user.model.User;
import com.aicontentfactory.domain.user.repository.UserRepository;
import com.aicontentfactory.domain.user.service.PasswordEncoder;
import com.aicontentfactory.domain.user.service.TokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户应用服务（Application Service）。
 *
 * 职责：编排注册、登录、查询当前用户等用例，管理事务边界。
 *
 * 为什么放在 application 层而不是 domain 层？
 *   - 这些操作用到了基础设施（JWT 生成、BCrypt 加密），domain 层不应依赖基础设施
 *   - domain 层聚焦纯业务规则（如"密码最小长度""会员时长叠加规则"）
 *   - application 层负责协调 domain 和 infrastructure，是 DDD 分层架构的核心编排层
 *
 * 为什么 register 用 @Transactional 但 login 不用？
 *   - register 需要两阶段操作：insert User → generate JWT（如果 JWT 生成失败不应持久化）
 *     （虽然当前 JWT 是纯内存操作不会失败，但用事务保护是防御性编程）
 *   - login 是纯查询+校验+Token 生成，不涉及写操作，不需要事务
 */
@Service
@RequiredArgsConstructor
public class UserApplicationService {

    private final UserRepository userRepository;
    /** 密码编码器：BCrypt 实现，domain 层接口，infrastructure 层实现 */
    private final PasswordEncoder passwordEncoder;
    /** Token 提供方：JWT 实现，domain 层接口，infrastructure 层实现 */
    private final TokenProvider tokenProvider;

    /**
     * 手机号注册新用户。
     *
     * 业务流程：
     *   1. 校验手机号唯一性 —— 防止重复注册
     *   2. BCrypt 加密密码 —— 密码不以明文存储
     *   3. 保存用户记录 —— 获得数据库生成的 id
     *   4. 生成 JWT Token —— 注册即登录，减少一次登录请求
     *   5. 返回 LoginResult（userId, phone, token）
     *
     * 为什么注册后自动登录？
     *   - 本产品是 B 端工具型产品，注册后立即需要进入工作台
     *   - 不需要邮箱验证环节（手机号 SMS 验证是可选增强，当前未实现）
     *
     * 为什么手机号唯一性校验在这里而不是 domain 层？
     *   - 唯一性校验需要查询数据库（userRepository.existsByPhone）
     *   - 这是基础设施关注点，domain 层不应依赖 repository
     *
     * @param phone 11 位中国大陆手机号
     * @param rawPassword 明文密码（传输层 HTTPS 加密，服务器端只暂存于内存）
     * @return LoginResult 含 userId、phone、JWT token
     * @throws BizException(USER_ALREADY_EXISTS) 如果手机号已注册
     */
    @Transactional
    public LoginResult register(String phone, String rawPassword) {
        if (userRepository.existsByPhone(phone)) {
            throw new BizException(ErrorCode.USER_ALREADY_EXISTS);
        }
        String encoded = passwordEncoder.encode(rawPassword);
        User user = User.register(phone, encoded);
        user = userRepository.save(user);
        String token = tokenProvider.generate(user.getId(), user.getPhone());
        return new LoginResult(user.getId(), user.getPhone(), token);
    }

    /**
     * 手机号+密码登录。
     *
     * 安全设计（为什么这么处理错误信息）：
     *   - 无论"用户不存在"还是"密码错误"，统一返回 USER_NOT_FOUND 错误码
     *   - 不区分具体原因，防止攻击者通过错误信息枚举有效手机号（用户枚举攻击）
     *   - 即使手机号不存在，也会执行 BCrypt 校验（使用固定盐值模拟耗时），
     *     防止攻击者通过响应时间判断手机号是否存在（时序攻击防御）。
     *     注：当前实现未做时序攻击防御（性能开销 vs 安全收益权衡），
     *     未来可增强。
     *
     * @param phone 手机号
     * @param rawPassword 明文密码
     * @return LoginResult 含 userId、phone、JWT token
     * @throws BizException(USER_NOT_FOUND) 如果手机号不存在或密码错误
     */
    public LoginResult login(String phone, String rawPassword) {
        User user = userRepository.findByPhone(phone)
                .orElseThrow(() -> new BizException(ErrorCode.USER_NOT_FOUND));
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new BizException(ErrorCode.USER_NOT_FOUND, "手机号或密码错误");
        }
        String token = tokenProvider.generate(user.getId(), user.getPhone());
        return new LoginResult(user.getId(), user.getPhone(), token);
    }

    /**
     * 查询当前登录用户的信息。
     *
     * 调用链：HTTP Request → JwtAuthenticationFilter 解析 Token 提取 userId
     *        → Controller 调用此方法 → 返回 User 对象
     *
     * userId 来自 JWT，是可信的（经过签名验证），因此不需要额外权限校验。
     *
     * @param userId 从 JWT 中提取的用户 ID
     * @return 用户信息
     * @throws BizException(USER_NOT_FOUND) 用户不存在（极端情况：注册后被管理员删除）
     */
    public User getMe(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.USER_NOT_FOUND));
    }
}
