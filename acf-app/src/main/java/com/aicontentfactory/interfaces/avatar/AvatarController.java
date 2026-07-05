package com.aicontentfactory.interfaces.avatar;

import com.aicontentfactory.application.avatar.AvatarApplicationService;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.avatar.model.AvatarClip;
import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import com.aicontentfactory.interfaces.avatar.dto.CreateAvatarProfileRequest;
import com.aicontentfactory.interfaces.avatar.dto.AvatarClipVO;
import com.aicontentfactory.interfaces.avatar.dto.AvatarProfileVO;
import com.aicontentfactory.interfaces.avatar.dto.GenerateAvatarRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 数字人接口。
 * 提供数字人视频生成、片段查询、形象档案查询的 REST API。
 */
@RestController
@RequestMapping("/api/avatar")
@RequiredArgsConstructor
public class AvatarController {

    private final AvatarApplicationService avatarApplicationService;

    /**
     * POST /api/avatar/{voiceClipId}/generate
     * 为指定配音片段生成数字人视频。
     */
    @PostMapping("/{voiceClipId}/generate")
    public Result<AvatarClipVO> generate(@PathVariable Long voiceClipId,
                                          @RequestBody GenerateAvatarRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();

        AvatarClip clip = avatarApplicationService.generate(voiceClipId,
                request.getAvatarProfileId(),
                userId);
        return Result.ok(AvatarClipVO.from(clip));
    }

    /**
     * GET /api/avatar/clips/{traceId}
     * 按 traceId 查询数字人片段列表。
     */
    @GetMapping("/clips/{traceId}")
    public Result<List<AvatarClipVO>> getClipsByTraceId(@PathVariable String traceId) {
        List<AvatarClip> clips = avatarApplicationService.getClipsByTraceId(traceId);
        List<AvatarClipVO> vos = clips.stream().map(AvatarClipVO::from).collect(Collectors.toList());
        return Result.ok(vos);
    }

    /**
     * GET /api/avatar/profiles
     * 查询当前用户的数字人形象档案列表。
     */
    @GetMapping("/profiles")
    public Result<List<AvatarProfileVO>> getProfiles() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();

        List<AvatarProfile> profiles = avatarApplicationService.getProfiles(userId);
        List<AvatarProfileVO> vos = profiles.stream().map(AvatarProfileVO::from).collect(Collectors.toList());
        return Result.ok(vos);
    }

    /**
     * POST /api/avatar/profiles/create
     * 根据上传的图片素材创建数字人形象档案。
     */
    @PostMapping("/profiles/create")
    public Result<AvatarProfileVO> createProfile(@RequestBody CreateAvatarProfileRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();
        AvatarProfile profile = avatarApplicationService.createProfileFromMaterial(
                userId,
                request.getSourceMaterialId(),
                request.getName()
        );
        return Result.ok(AvatarProfileVO.from(profile));
    }
}
