package com.aicontentfactory.application.admin.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class AdminDashboard {
    private long totalUsers;
    private long adminUsers;
    private long activeMembers;
    private long paidOrdersToday;
    private BigDecimal revenueToday;
    private long contentDraftsToday;
    private long voiceSuccessToday;
    private long avatarSuccessToday;
    private long publishSuccessToday;
    private long totalMaterials;
    private long publishAccounts;
    private long pendingTasks;
    private long failedTasks;
}
