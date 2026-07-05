package com.aicontentfactory.interfaces.membership.dto;

import com.aicontentfactory.domain.membership.model.Membership;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class MembershipVO {
    private Long userId;
    private LocalDateTime expireTime;
    private boolean active;
    private Integer status;

    public static MembershipVO from(Membership m) {
        MembershipVO vo = new MembershipVO();
        vo.setUserId(m.getUserId());
        vo.setExpireTime(m.getExpireTime());
        vo.setActive(m.isActive());
        vo.setStatus(m.getStatus());
        return vo;
    }
}
