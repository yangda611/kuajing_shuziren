package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.user.model.User;
import com.aicontentfactory.domain.user.model.UserRole;
import com.aicontentfactory.domain.user.repository.UserRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 用户仓储实现。
 * 将领域层的 UserRepository 接口适配到 MyBatis-Plus 的 UserDO/UserMapper。
 * 为什么需要这一层转换？——domain 层不能依赖 MyBatis-Plus，但 infrastructure 层可以。
 * 这一层承担了 DO ↔ Domain 的映射职责，保持 domain 纯净。
 */
@Repository
@RequiredArgsConstructor
public class UserRepositoryImpl implements UserRepository {

    private final UserMapper userMapper;

    @Override
    public Optional<User> findById(Long id) {
        UserDO userDO = userMapper.selectById(id);
        return Optional.ofNullable(userDO).map(this::toDomain);
    }

    @Override
    public Optional<User> findByPhone(String phone) {
        UserDO userDO = userMapper.selectOne(
                new LambdaQueryWrapper<UserDO>().eq(UserDO::getPhone, phone));
        return Optional.ofNullable(userDO).map(this::toDomain);
    }

    @Override
    public User save(User user) {
        UserDO userDO = toDO(user);
        if (user.getId() == null) {
            userMapper.insert(userDO);
        } else {
            userMapper.updateById(userDO);
        }
        return toDomain(userDO);
    }

    @Override
    public boolean existsByPhone(String phone) {
        return userMapper.exists(new LambdaQueryWrapper<UserDO>().eq(UserDO::getPhone, phone));
    }

    @Override
    public long countAll() {
        return userMapper.selectCount(new LambdaQueryWrapper<>());
    }

    @Override
    public long countByRole(String role) {
        return userMapper.selectCount(new LambdaQueryWrapper<UserDO>().eq(UserDO::getRole, role));
    }

    @Override
    public long countByPhoneLike(String phone) {
        LambdaQueryWrapper<UserDO> wrapper = new LambdaQueryWrapper<>();
        if (phone != null && !phone.isEmpty()) {
            wrapper.like(UserDO::getPhone, phone);
        }
        return userMapper.selectCount(wrapper);
    }

    @Override
    public List<User> findAll(int offset, int limit, String phone) {
        LambdaQueryWrapper<UserDO> wrapper = new LambdaQueryWrapper<>();
        if (phone != null && !phone.isEmpty()) {
            wrapper.like(UserDO::getPhone, phone);
        }
        wrapper.orderByDesc(UserDO::getId).last("LIMIT " + offset + "," + limit);
        return userMapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    private User toDomain(UserDO userDO) {
        return new User(userDO.getId(), userDO.getPhone(), userDO.getPasswordHash(),
                userDO.getNickname(), userDO.getAvatar(), userDO.getStatus(), UserRole.from(userDO.getRole()));
    }

    private UserDO toDO(User user) {
        UserDO userDO = new UserDO();
        userDO.setId(user.getId());
        userDO.setPhone(user.getPhone());
        userDO.setPasswordHash(user.getPasswordHash());
        userDO.setNickname(user.getNickname());
        userDO.setAvatar(user.getAvatar());
        userDO.setStatus(user.getStatus());
        userDO.setRole(user.getRole() == null ? UserRole.USER.name() : user.getRole().name());
        return userDO;
    }
}
