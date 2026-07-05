package com.aicontentfactory.domain.user.repository;

import com.aicontentfactory.domain.user.model.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository {
    Optional<User> findById(Long id);

    Optional<User> findByPhone(String phone);

    User save(User user);

    boolean existsByPhone(String phone);

    long countAll();

    long countByRole(String role);

    long countByPhoneLike(String phone);

    List<User> findAll(int offset, int limit, String phone);
}
