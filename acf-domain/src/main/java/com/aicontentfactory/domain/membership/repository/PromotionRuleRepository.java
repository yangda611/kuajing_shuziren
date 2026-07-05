package com.aicontentfactory.domain.membership.repository;

import com.aicontentfactory.domain.membership.model.PromotionRule;

import java.util.List;
import java.util.Optional;

public interface PromotionRuleRepository {
    Optional<PromotionRule> findByCode(String code);
    List<PromotionRule> findAllEnabled();
    List<PromotionRule> findAll();
    PromotionRule save(PromotionRule rule);
    long countUserUses(Long userId, String promotionCode);
}
