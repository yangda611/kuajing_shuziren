package com.aicontentfactory.domain.membership.repository;

import com.aicontentfactory.domain.membership.model.Membership;

import java.util.Optional;

public interface MembershipRepository {
    Optional<Membership> findByUserId(Long userId);
    Membership save(Membership m);
}
