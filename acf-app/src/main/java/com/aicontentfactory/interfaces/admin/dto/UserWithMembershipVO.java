package com.aicontentfactory.interfaces.admin.dto;

import com.aicontentfactory.domain.membership.model.Membership;
import com.aicontentfactory.domain.user.model.User;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserWithMembershipVO {
    private Long id;
    private String phone;
    private String nickname;
    private String avatar;
    private Integer status;
    private String role;
    private boolean admin;
    private boolean superAdmin;
    private LocalDateTime membershipExpireTime;
    private Integer membershipStatus;
    private boolean membershipActive;
    private Integer avatarVideoLimit;
    private Integer audioLimit;
    private Long avatarVideosUsed;
    private Long audiosUsed;

    public static UserWithMembershipVO from(User user, Membership membership) {
        UserWithMembershipVO vo = new UserWithMembershipVO();
        vo.setId(user.getId());
        vo.setPhone(user.getPhone());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setStatus(user.getStatus());
        vo.setRole(user.getRole().name());
        vo.setAdmin(user.getRole().canAccessAdmin());
        vo.setSuperAdmin(user.getRole().canManageAdmins());
        if (membership != null) {
            vo.setMembershipExpireTime(membership.getExpireTime());
            vo.setMembershipStatus(membership.getStatus());
            vo.setMembershipActive(membership.isActive());
        }
        return vo;
    }
}
