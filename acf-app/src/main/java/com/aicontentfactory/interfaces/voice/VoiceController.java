package com.aicontentfactory.interfaces.voice;

import com.aicontentfactory.application.voice.VoiceApplicationService;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.voice.model.VoiceClip;
import com.aicontentfactory.domain.voice.model.VoiceProfile;
import com.aicontentfactory.interfaces.voice.dto.CloneVoiceProfileRequest;
import com.aicontentfactory.interfaces.voice.dto.GenerateVoiceRequest;
import com.aicontentfactory.interfaces.voice.dto.VoiceClipVO;
import com.aicontentfactory.interfaces.voice.dto.VoiceProfileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 配音接口。
 * 提供配音生成、片段查询、音色档案查询的 REST API。
 */
@RestController
@RequestMapping("/api/voice")
@RequiredArgsConstructor
public class VoiceController {

    private final VoiceApplicationService voiceApplicationService;

    /**
     * POST /api/voice/{contentDraftId}/generate
     * 为指定内容草稿生成配音。
     */
    @PostMapping("/{contentDraftId}/generate")
    public Result<VoiceClipVO> generate(@PathVariable Long contentDraftId,
                                        @RequestBody GenerateVoiceRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();

        VoiceClip clip = voiceApplicationService.generate(contentDraftId,
                request.getVoiceProfileId(),
                request.getEmotion(),
                request.getSpeed(),
                request.getLanguage(),
                userId);
        return Result.ok(VoiceClipVO.from(clip));
    }

    /**
     * GET /api/voice/clips/{traceId}
     * 按 traceId 查询配音片段列表。
     */
    @GetMapping("/clips/{traceId}")
    public Result<List<VoiceClipVO>> getClipsByTraceId(@PathVariable String traceId) {
        List<VoiceClip> clips = voiceApplicationService.getClipsByTraceId(traceId);
        List<VoiceClipVO> vos = clips.stream().map(VoiceClipVO::from).collect(Collectors.toList());
        return Result.ok(vos);
    }

    /**
     * GET /api/voice/profiles
     * 查询当前用户的音色档案列表。
     */
    @GetMapping("/profiles")
    public Result<List<VoiceProfileVO>> getProfiles() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();

        List<VoiceProfile> profiles = voiceApplicationService.getProfiles(userId);
        List<VoiceProfileVO> vos = profiles.stream().map(VoiceProfileVO::from).collect(Collectors.toList());
        return Result.ok(vos);
    }

    /**
     * POST /api/voice/profiles/clone
     * 根据上传的音频素材克隆音色档案。
     */
    @PostMapping("/profiles/clone")
    public Result<VoiceProfileVO> cloneProfile(@RequestBody CloneVoiceProfileRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();
        VoiceProfile profile = voiceApplicationService.cloneProfile(
                userId,
                request.getSourceMaterialId(),
                request.getName(),
                request.getSupportedLanguages()
        );
        return Result.ok(VoiceProfileVO.from(profile));
    }
}
