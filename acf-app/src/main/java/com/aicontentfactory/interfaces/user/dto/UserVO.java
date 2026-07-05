package com.aicontentfactory.interfaces.user.dto;

import com.aicontentfactory.domain.user.model.User;
import lombok.Data;

@Data
public class UserVO {
    private Long id;
    private String phone;
    private String nickname;
    private String avatar;
    private Integer status;
    private String role;
    private boolean admin;
    private boolean superAdmin;

    public static UserVO from(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setPhone(user.getPhone());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setStatus(user.getStatus());
        vo.setRole(user.getRole().name());
        vo.setAdmin(user.getRole().canAccessAdmin());
        vo.setSuperAdmin(user.getRole().canManageAdmins());
        return vo;
    }
}
