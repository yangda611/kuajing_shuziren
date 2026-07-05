package com.aicontentfactory.interfaces.content;

import com.aicontentfactory.application.content.ContentApplicationService;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.content.model.ContentDraft;
import com.aicontentfactory.interfaces.content.dto.ContentDraftVO;
import com.aicontentfactory.interfaces.content.dto.ParseContentRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/**
 * 内容流水线接口。
 * 提供内容解析、文案改写、法务审核的 REST API。
 */
@RestController
@RequestMapping("/api/content")
@RequiredArgsConstructor
public class ContentController {

    private final ContentApplicationService contentApplicationService;

    /**
     * POST /api/content/parse
     * 创建内容草稿并入队改写任务。
     */
    @PostMapping("/parse")
    public Result<ContentDraftVO> parse(@RequestBody ParseContentRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();

        ContentDraft draft = contentApplicationService.parse(userId,
                request.getSourceType(),
                request.getReferenceUrl(),
                request.getRawText(),
                request.getLanguage(),
                request.getPipelineMode());
        return Result.ok(ContentDraftVO.from(draft));
    }

    /**
     * POST /api/content/{id}/rewrite
     * 对已有草稿手动触发文案改写。
     */
    @PostMapping("/{id}/rewrite")
    public Result<Void> rewrite(@PathVariable Long id, @RequestBody ParseContentRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();

        contentApplicationService.triggerRewrite(id, userId, request.getPlatform());
        return Result.ok();
    }

    @PostMapping("/{id}/rewrite-text")
    public Result<ContentDraftVO> saveRewriteText(@PathVariable Long id, @RequestBody ParseContentRequest request) {
        ContentDraft draft = contentApplicationService.saveRewrittenText(id, request.getRawText());
        return Result.ok(ContentDraftVO.from(draft));
    }

    /**
     * POST /api/content/{id}/legal-review
     * 对已有草稿手动触发法务审核。
     */
    @PostMapping("/{id}/legal-review")
    public Result<Void> legalReview(@PathVariable Long id) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();

        contentApplicationService.triggerLegalReview(id, userId);
        return Result.ok();
    }

    /**
     * GET /api/content/{traceId}
     * 按 traceId 查询内容草稿。
     */
    @GetMapping("/{traceId}")
    public Result<ContentDraftVO> getByTraceId(@PathVariable String traceId) {
        ContentDraft draft = contentApplicationService.getByTraceId(traceId);
        return Result.ok(ContentDraftVO.from(draft));
    }
}
