package com.aicontentfactory.interfaces.publish;

import com.aicontentfactory.application.publish.PublishApplicationService;
import com.aicontentfactory.common.enums.PlatformType;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.publish.model.PublishAccount;
import com.aicontentfactory.domain.publish.model.PublishTask;
import com.aicontentfactory.interfaces.publish.dto.BindAccountRequest;
import com.aicontentfactory.interfaces.publish.dto.CreatePublishRequest;
import com.aicontentfactory.interfaces.publish.dto.ImportCookiesRequest;
import com.aicontentfactory.interfaces.publish.dto.PublishAccountVO;
import com.aicontentfactory.interfaces.publish.dto.PublishTaskVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 发布接口。
 * 提供平台账号绑定、解绑、发布任务创建与查询的 REST API。
 */
@RestController
@RequestMapping("/api/publish")
@RequiredArgsConstructor
public class PublishController {

    private final PublishApplicationService publishApplicationService;

    /**
     * GET /api/publish/accounts
     * 查询当前用户已绑定的平台账号。
     */
    @GetMapping("/accounts")
    public Result<List<PublishAccountVO>> getAccounts() {
        Long userId = getCurrentUserId();
        List<PublishAccount> accounts = publishApplicationService.getAccounts(userId);
        List<PublishAccountVO> vos = accounts.stream().map(PublishAccountVO::from).collect(Collectors.toList());
        return Result.ok(vos);
    }

    /**
     * POST /api/publish/accounts
     * 绑定新的平台账号。
     */
    @PostMapping("/accounts")
    public Result<PublishAccountVO> bindAccount(@RequestBody BindAccountRequest request) {
        Long userId = getCurrentUserId();
        PlatformType platform = PlatformType.valueOf(request.getPlatform().toUpperCase());
        PublishAccount account = publishApplicationService.bindAccount(userId, platform, request.getPlatformAccountId());
        return Result.ok(PublishAccountVO.from(account));
    }

    /**
     * DELETE /api/publish/accounts/{accountId}
     * 解绑平台账号。
     */
    @DeleteMapping("/accounts/{accountId}")
    public Result<Void> unbindAccount(@PathVariable Long accountId) {
        Long userId = getCurrentUserId();
        publishApplicationService.unbindAccount(userId, accountId);
        return Result.ok();
    }

    /**
     * POST /api/publish/accounts/{accountId}/cookies
     * 导入浏览器 Cookie 到指定平台账号。
     * Cookie 用于浏览器自动化登录，无需平台 OAuth。
     * <p>
     * 用户如何导出 Cookie：
     * 1. 在 Chrome 浏览器中打开目标平台的创作者页面并登录。
     * 2. 按 F12 打开开发者工具，切换到 "Application" (应用程序) 标签页。
     * 3. 在左侧 Storage > Cookies 下选择当前域名。
     * 4. 使用 "EditThisCookie" 浏览器扩展一键导出所有 Cookie 为 JSON 数组。
     * 5. 将导出的 JSON 数组作为请求体发送到此接口。
     * <p>
     * 示例请求体:
     * {
     *   "cookies": "[{\"name\":\"sessionid\",\"value\":\"abc123\",\"domain\":\".douyin.com\",\"path\":\"/\",\"httpOnly\":true,\"secure\":true,\"sameSite\":\"Lax\"}]"
     * }
     */
    @PostMapping("/accounts/{accountId}/cookies")
    public Result<PublishAccountVO> importCookies(@PathVariable Long accountId,
                                                   @RequestBody ImportCookiesRequest request) {
        Long userId = getCurrentUserId();
        PublishAccount account = publishApplicationService.importCookies(userId, accountId, request.getCookies());
        return Result.ok(PublishAccountVO.from(account));
    }

    /**
     * POST /api/publish/tasks
     * 创建发布任务。
     */
    @PostMapping("/tasks")
    public Result<List<PublishTaskVO>> createTasks(@RequestBody CreatePublishRequest request) {
        Long userId = getCurrentUserId();
        List<PublishTask> tasks = publishApplicationService.createTasks(
                userId,
                request.getComposeWorkId(),
                request.getPublishTitle(),
                request.getHashtags(),
                request.getPublishMode(),
                request.getPlatformAccountIds()
        );
        List<PublishTaskVO> vos = tasks.stream().map(PublishTaskVO::from).collect(Collectors.toList());
        return Result.ok(vos);
    }

    /**
     * GET /api/publish/tasks/{traceId}
     * 按 traceId 查询发布任务。
     */
    @GetMapping("/tasks/{traceId}")
    public Result<List<PublishTaskVO>> getTasksByTraceId(@PathVariable String traceId) {
        List<PublishTask> tasks = publishApplicationService.getTasksByTraceId(traceId);
        List<PublishTaskVO> vos = tasks.stream().map(PublishTaskVO::from).collect(Collectors.toList());
        return Result.ok(vos);
    }

    private Long getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (Long) auth.getPrincipal();
    }
}
