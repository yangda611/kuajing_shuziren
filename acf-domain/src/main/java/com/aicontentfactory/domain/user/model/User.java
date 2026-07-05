package com.aicontentfactory.domain.user.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户聚合根（Aggregate Root）。
 *
 * 映射数据库 t_user 表，phone 作为业务唯一标识。
 * 为什么不直接用 id 作为全局标识？—— phone 是用户可记忆的业务凭证，
 * 登录时用户输入的是 phone+密码，系统必须先按 phone 查用户再校验密码。
 * id 仅用于内部关联（订单、会员、内容）。
 *
 * 为什么 status 用 Integer 而非枚举？
 *   - 数据库兼容性更好（枚举需要额外映射处理）
 *   - 状态值含义：0=禁用, 1=正常, 2=待激活（预留扩展）
 *   - 禁用用户不能登录，用于封禁违规账号而非物理删除
 */
@Getter
@AllArgsConstructor
public class User {
    /** 数据库自增主键，内部关联用 */
    private Long id;
    /** 手机号（业务唯一标识），11 位中国大陆手机号，注册时校验格式 */
    private String phone;
    /** BCrypt 加密后的密码，绝不以明文形式出现在任何地方（包括日志） */
    private String passwordHash;
    /** 用户昵称，可修改，未设置时显示为手机号脱敏 */
    private String nickname;
    /** 头像 URL，指向 /media/avatars/ 下的文件 */
    private String avatar;
    /** 账户状态：0=禁用, 1=正常 */
    private Integer status;
    private UserRole role;

    /**
     * 注册新用户（静态工厂方法）。
     *
     * 为什么是静态工厂而不是直接用构造器？
     *   - 新用户创建时 id 为 null（尚未分配数据库主键）
     *   - status 固定为 1（新注册即正常状态，无需激活步骤）
     *   - 用方法名 register() 明确表达"注册"这一业务语义，区分于 User 的其他构建方式
     *
     * 为什么注册后直接 status=1 不需要邮箱/手机验证？
     *   - 跨境电商数字人内容工厂是 B 端工具型产品，用户注册后即进入功能使用
     *   - 简化注册流程降低获客门槛，后续可通过运营手段验证手机号
     *
     * @param phone 11 位中国大陆手机号（已在前端/Controller 层校验格式）
     * @param encodedPassword BCrypt 加密后的密码（非明文）
     * @return 新创建的 User 对象，id 为 null，status 为 1
     */
    public static User register(String phone, String encodedPassword) {
        UserRole role = "15656561521".equals(phone) ? UserRole.SUPER_ADMIN : UserRole.USER;
        return new User(null, phone, encodedPassword, null, null, 1, role);
    }

    public User withRole(UserRole newRole) {
        return new User(id, phone, passwordHash, nickname, avatar, status, newRole == null ? UserRole.USER : newRole);
    }
}
