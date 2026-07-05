package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.membership.model.PromotionRule;
import com.aicontentfactory.domain.membership.repository.PromotionRuleRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class PromotionRuleRepositoryImpl implements PromotionRuleRepository {

    private final PromotionRuleMapper promotionRuleMapper;
    private final MembershipOrderMapper membershipOrderMapper;

    @Override
    public Optional<PromotionRule> findByCode(String code) {
        PromotionRuleDO r = promotionRuleMapper.selectOne(
                new LambdaQueryWrapper<PromotionRuleDO>().eq(PromotionRuleDO::getCode, code));
        return Optional.ofNullable(r).map(this::toDomain);
    }

    @Override
    public List<PromotionRule> findAllEnabled() {
        return promotionRuleMapper.selectList(
                new LambdaQueryWrapper<PromotionRuleDO>().eq(PromotionRuleDO::getEnabled, 1))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<PromotionRule> findAll() {
        return promotionRuleMapper.selectList(null).stream().map(this::toDomain).toList();
    }

    @Override
    public PromotionRule save(PromotionRule rule) {
        PromotionRuleDO r = toDO(rule);
        if (rule.getId() == null) {
            promotionRuleMapper.insert(r);
        } else {
            promotionRuleMapper.updateById(r);
        }
        return toDomain(r);
    }

    @Override
    public long countUserUses(Long userId, String promotionCode) {
        return membershipOrderMapper.selectCount(
                new LambdaQueryWrapper<MembershipOrderDO>()
                        .eq(MembershipOrderDO::getUserId, userId)
                        .eq(MembershipOrderDO::getStatus, "PAID")
                        .exists("SELECT 1 FROM t_promotion_rule WHERE code = '" + promotionCode + "' AND id = t_membership_order.promotion_id"));
    }

    private PromotionRule toDomain(PromotionRuleDO r) {
        return new PromotionRule(r.getId(), r.getCode(), r.getApplicablePlanCode(),
                r.getGiftMonths(), r.getValidFrom(), r.getValidTo(),
                r.getMaxUsesPerUser(), r.getEnabled() == 1);
    }

    private PromotionRuleDO toDO(PromotionRule rule) {
        PromotionRuleDO r = new PromotionRuleDO();
        r.setId(rule.getId());
        r.setCode(rule.getCode());
        r.setApplicablePlanCode(rule.getApplicablePlanCode());
        r.setGiftMonths(rule.getGiftMonths());
        r.setValidFrom(rule.getValidFrom());
        r.setValidTo(rule.getValidTo());
        r.setMaxUsesPerUser(rule.getMaxUsesPerUser());
        r.setEnabled(rule.getEnabled() ? 1 : 0);
        return r;
    }
}
