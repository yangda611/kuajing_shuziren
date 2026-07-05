package com.aicontentfactory.interfaces.compose;

import com.aicontentfactory.application.compose.ComposeApplicationService;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.compose.model.ComposeWork;
import com.aicontentfactory.interfaces.compose.dto.ComposeWorkVO;
import com.aicontentfactory.interfaces.compose.dto.GenerateComposeRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 成片合成接口。
 * 提供成片合成生成、作品查询的 REST API。
 */
@RestController
@RequestMapping("/api/compose")
@RequiredArgsConstructor
public class ComposeController {

    private final ComposeApplicationService composeApplicationService;

    /**
     * POST /api/compose/{avatarClipId}/generate
     * 为指定数字人片段生成成片合成作品。
     */
    @PostMapping("/{avatarClipId}/generate")
    public Result<ComposeWorkVO> generate(@PathVariable Long avatarClipId,
                                          @RequestBody GenerateComposeRequest request) {
        ComposeWork work = composeApplicationService.generate(
                avatarClipId,
                request.getCoverTitle(),
                request.getCoverSubtitle(),
                request.getSubtitleText(),
                request.getSubtitleLanguage(),
                request.getBgmMaterialId(),
                request.getTemplateCode(),
                request.getSmartClipEnabled()
        );
        return Result.ok(ComposeWorkVO.from(work));
    }

    /**
     * GET /api/compose/works/{traceId}
     * 按 traceId 查询合成作品列表。
     */
    @GetMapping("/works/{traceId}")
    public Result<List<ComposeWorkVO>> getWorksByTraceId(@PathVariable String traceId) {
        List<ComposeWork> works = composeApplicationService.getWorksByTraceId(traceId);
        List<ComposeWorkVO> vos = works.stream().map(ComposeWorkVO::from).collect(Collectors.toList());
        return Result.ok(vos);
    }
}
