package com.aicontentfactory.interfaces.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ChangeUserRoleRequest {
    @NotBlank(message = "角色不能为空")
    private String role;
}
