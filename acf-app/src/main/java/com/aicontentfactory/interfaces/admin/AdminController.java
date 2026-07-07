package com.aicontentfactory.interfaces.admin;

import com.aicontentfactory.application.admin.AdminApplicationService;
import com.aicontentfactory.application.admin.dto.AdminDashboard;
import com.aicontentfactory.application.material.MaterialApplicationService;
import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.common.result.PageResult;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.membership.model.Membership;
import com.aicontentfactory.domain.membership.model.MembershipOrder;
import com.aicontentfactory.domain.membership.model.PromotionRule;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import com.aicontentfactory.domain.user.model.User;
import com.aicontentfactory.domain.user.model.UserRole;
import com.aicontentfactory.interfaces.admin.dto.AdjustMembershipRequest;
import com.aicontentfactory.interfaces.admin.dto.AdjustMaterialQuotaRequest;
import com.aicontentfactory.interfaces.admin.dto.AdminOrderVO;
import com.aicontentfactory.interfaces.admin.dto.BatchDeleteMaterialsRequest;
import com.aicontentfactory.interfaces.admin.dto.BatchUpdateMaterialStatusRequest;
import com.aicontentfactory.interfaces.admin.dto.ChangeUserRoleRequest;
import com.aicontentfactory.interfaces.admin.dto.CreatePromotionRequest;
import com.aicontentfactory.interfaces.admin.dto.PromotionVO;
import com.aicontentfactory.interfaces.admin.dto.SyncOfficialMaterialsRequest;
import com.aicontentfactory.interfaces.admin.dto.UpdateMaterialRequest;
import com.aicontentfactory.interfaces.admin.dto.UserWithMembershipVO;
import com.aicontentfactory.interfaces.material.dto.MaterialUsageVO;
import com.aicontentfactory.interfaces.material.dto.MaterialVO;
import com.aicontentfactory.interfaces.task.dto.TaskJobVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminApplicationService adminApplicationService;
    private final MaterialApplicationService materialApplicationService;
    private final TaskQueueService taskQueueService;

    @GetMapping("/dashboard")
    public Result<AdminDashboard> dashboard() {
        return Result.ok(adminApplicationService.dashboard());
    }

    @GetMapping("/users")
    public Result<PageResult<UserWithMembershipVO>> listUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String phone) {
        PageResult<User> pageResult = adminApplicationService.listUsers(page, size, phone);
        List<UserWithMembershipVO> vos = new ArrayList<>();
        for (User user : pageResult.getData()) {
            Membership membership = adminApplicationService.getUserMembership(user.getId()).orElse(null);
            UserWithMembershipVO vo = UserWithMembershipVO.from(user, membership);
            MaterialApplicationService.MaterialUsage usage = materialApplicationService.getUsage(user.getId());
            vo.setAvatarVideoLimit(usage.avatarVideoLimit());
            vo.setAudioLimit(usage.audioLimit());
            vo.setAvatarVideosUsed(usage.avatarVideosUsed());
            vo.setAudiosUsed(usage.audiosUsed());
            vos.add(vo);
        }
        PageResult<UserWithMembershipVO> result = new PageResult<>(
                pageResult.getTotal(), pageResult.getPageNo(), pageResult.getPageSize(), vos);
        return Result.ok(result);
    }

    @PostMapping("/users/{userId}/adjust-membership")
    public Result<Membership> adjustMembership(
            @PathVariable Long userId,
            @Valid @RequestBody AdjustMembershipRequest request) {
        Membership membership = adminApplicationService.adjustMembership(userId, request.getTotalMonths());
        return Result.ok(membership);
    }

    @GetMapping("/users/{userId}/material-usage")
    public Result<MaterialUsageVO> materialUsage(@PathVariable Long userId) {
        return Result.ok(MaterialUsageVO.from(materialApplicationService.getUsage(userId)));
    }

    @PostMapping("/users/{userId}/material-quota")
    public Result<MaterialUsageVO> adjustMaterialQuota(
            @PathVariable Long userId,
            @RequestBody AdjustMaterialQuotaRequest request) {
        materialApplicationService.adjustQuota(userId, request.getAvatarVideoLimit(), request.getAudioLimit());
        return Result.ok(MaterialUsageVO.from(materialApplicationService.getUsage(userId)));
    }

    @PostMapping("/users/{userId}/role")
    public Result<UserWithMembershipVO> changeUserRole(
            @PathVariable Long userId,
            @Valid @RequestBody ChangeUserRoleRequest request) {
        User updated = adminApplicationService.changeUserRole(currentUserId(), userId, parseRole(request.getRole()));
        Membership membership = adminApplicationService.getUserMembership(updated.getId()).orElse(null);
        return Result.ok(UserWithMembershipVO.from(updated, membership));
    }

    @GetMapping("/orders")
    public Result<PageResult<AdminOrderVO>> listOrders(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        PageResult<MembershipOrder> pageResult = adminApplicationService.listOrders(page, size, status);
        List<AdminOrderVO> vos = pageResult.getData().stream().map(AdminOrderVO::from).toList();
        PageResult<AdminOrderVO> result = new PageResult<>(
                pageResult.getTotal(), pageResult.getPageNo(), pageResult.getPageSize(), vos);
        return Result.ok(result);
    }

    @GetMapping("/tasks")
    public PageResult<TaskJobVO> listTasks(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String taskType,
            @RequestParam(required = false) String status) {
        PageResult<TaskJob> pageResult = taskQueueService.findTasks(userId, taskType, status, page, size);
        List<TaskJobVO> vos = pageResult.getData().stream().map(TaskJobVO::from).toList();
        return new PageResult<>(pageResult.getTotal(), pageResult.getPageNo(), pageResult.getPageSize(), vos);
    }

    @GetMapping("/users/{userId}/tasks")
    public PageResult<TaskJobVO> listUserTasks(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String taskType,
            @RequestParam(required = false) String status) {
        PageResult<TaskJob> pageResult = taskQueueService.findTasks(userId, taskType, status, page, size);
        List<TaskJobVO> vos = pageResult.getData().stream().map(TaskJobVO::from).toList();
        return new PageResult<>(pageResult.getTotal(), pageResult.getPageNo(), pageResult.getPageSize(), vos);
    }

    @GetMapping("/promotions")
    public Result<List<PromotionVO>> listPromotions() {
        List<PromotionVO> vos = adminApplicationService.listPromotions().stream()
                .map(PromotionVO::from).toList();
        return Result.ok(vos);
    }

    @PostMapping("/promotions")
    public Result<PromotionVO> createPromotion(@Valid @RequestBody CreatePromotionRequest request) {
        PromotionRule rule = adminApplicationService.createPromotion(
                request.getCode(), request.getApplicablePlanCode(),
                request.getGiftMonths(), request.getValidFrom(),
                request.getValidTo(), request.getMaxUsesPerUser());
        return Result.ok(PromotionVO.from(rule));
    }

    @PostMapping("/promotions/{code}/disable")
    public Result<Void> disablePromotion(@PathVariable String code) {
        adminApplicationService.disablePromotion(code);
        return Result.ok();
    }

    @GetMapping("/materials")
    public Result<List<MaterialVO>> listMaterials(
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long ownerUserId,
            @RequestParam(required = false) String status) {
        List<MaterialVO> vos = materialApplicationService.listAdmin(scope, type, category, ownerUserId, status)
                .stream().map(MaterialVO::from).toList();
        return Result.ok(vos);
    }

    @PostMapping(value = "/materials/official/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<MaterialVO> uploadOfficialMaterial(@RequestParam("file") MultipartFile file,
                                                     @RequestParam(value = "category", required = false) String category,
                                                     @RequestParam(value = "displayName", required = false) String displayName,
                                                     @RequestParam(value = "tags", required = false) String tags,
                                                     @RequestParam(value = "durationSeconds", required = false) Integer durationSeconds) {
        Material material = materialApplicationService.uploadOfficial(category, displayName, tags, file, durationSeconds);
        return Result.ok(MaterialVO.from(material));
    }

    @PostMapping("/materials/official/sync")
    public Result<List<MaterialVO>> syncOfficialMaterials(@RequestBody SyncOfficialMaterialsRequest request) {
        List<MaterialVO> vos = materialApplicationService
                .syncOfficialVideosFromStorage(request.getPrefix(), request.getCategory(), request.getTags())
                .stream().map(MaterialVO::from).toList();
        return Result.ok(vos);
    }

    @PostMapping("/materials/{id}")
    public Result<MaterialVO> updateMaterial(@PathVariable Long id, @RequestBody UpdateMaterialRequest request) {
        Material material = materialApplicationService.adminUpdate(id, request.getDisplayName(), request.getCategory(),
                request.getTags(), request.getStatus(), request.getSortOrder(), request.getOwnerUserId());
        return Result.ok(MaterialVO.from(material));
    }

    @PostMapping(value = "/materials/{id}/replace", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<MaterialVO> replaceMaterialFile(@PathVariable Long id,
                                                  @RequestParam("file") MultipartFile file,
                                                  @RequestParam(value = "durationSeconds", required = false) Integer durationSeconds) {
        Material material = materialApplicationService.adminReplaceFile(id, file, durationSeconds);
        return Result.ok(MaterialVO.from(material));
    }

    @PostMapping("/materials/batch-status")
    public Result<List<MaterialVO>> batchUpdateMaterialStatus(@RequestBody BatchUpdateMaterialStatusRequest request) {
        List<MaterialVO> vos = materialApplicationService
                .adminBatchUpdateStatus(request.getIds(), request.getStatus())
                .stream().map(MaterialVO::from).toList();
        return Result.ok(vos);
    }

    @PostMapping("/materials/batch-delete")
    public Result<Void> batchDeleteMaterials(@RequestBody BatchDeleteMaterialsRequest request) {
        materialApplicationService.adminDelete(request.getIds() != null ? request.getIds() : List.of());
        return Result.ok();
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (Long) auth.getPrincipal();
    }

    private UserRole parseRole(String role) {
        try {
            return UserRole.valueOf(role.trim().toUpperCase());
        } catch (Exception e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "不支持的角色: " + role);
        }
    }
}
