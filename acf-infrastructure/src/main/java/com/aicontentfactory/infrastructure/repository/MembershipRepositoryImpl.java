package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.membership.model.Membership;
import com.aicontentfactory.domain.membership.repository.MembershipRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MembershipRepositoryImpl implements MembershipRepository {

    private final MembershipMapper membershipMapper;

    @Override
    public Optional<Membership> findByUserId(Long userId) {
        MembershipDO membershipDO = membershipMapper.selectOne(
                new LambdaQueryWrapper<MembershipDO>().eq(MembershipDO::getUserId, userId));
        return Optional.ofNullable(membershipDO).map(this::toDomain);
    }

    @Override
    public Membership save(Membership m) {
        MembershipDO membershipDO = toDO(m);
        if (m.getId() == null) {
            membershipMapper.insert(membershipDO);
        } else {
            membershipMapper.updateById(membershipDO);
        }
        return toDomain(membershipDO);
    }

    private Membership toDomain(MembershipDO d) {
        return new Membership(d.getId(), d.getUserId(), d.getExpireTime(), d.getStatus());
    }

    private MembershipDO toDO(Membership m) {
        MembershipDO d = new MembershipDO();
        d.setId(m.getId());
        d.setUserId(m.getUserId());
        d.setExpireTime(m.getExpireTime());
        d.setStatus(m.getStatus());
        return d;
    }
}
