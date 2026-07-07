package com.aicontentfactory.interfaces.material;

import com.aicontentfactory.application.material.MaterialApplicationService;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.interfaces.material.dto.MaterialUsageVO;
import com.aicontentfactory.interfaces.material.dto.MaterialVO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/material")
@RequiredArgsConstructor
public class MaterialController {

    private final MaterialApplicationService materialApplicationService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<MaterialVO> upload(@RequestParam("file") MultipartFile file,
                                     @RequestParam("type") String type,
                                     @RequestParam(value = "category", required = false) String category,
                                     @RequestParam(value = "displayName", required = false) String displayName,
                                     @RequestParam(value = "tags", required = false) String tags,
                                     @RequestParam(value = "durationSeconds", required = false) Integer durationSeconds) {
        Long userId = currentUserId();
        Material material = materialApplicationService.uploadUser(userId, type, category, displayName, tags, file, durationSeconds);
        return Result.ok(MaterialVO.from(material));
    }

    @GetMapping("/list")
    public Result<List<MaterialVO>> list(@RequestParam(value = "scope", required = false) String scope,
                                         @RequestParam(value = "type", required = false) String type,
                                         @RequestParam(value = "category", required = false) String category) {
        Long userId = currentUserId();
        List<MaterialVO> vos = materialApplicationService.listVisible(userId, scope, type, category)
                .stream().map(MaterialVO::from).toList();
        return Result.ok(vos);
    }

    @GetMapping("/usage")
    public Result<MaterialUsageVO> usage() {
        return Result.ok(MaterialUsageVO.from(materialApplicationService.getUsage(currentUserId())));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        materialApplicationService.deleteOwn(currentUserId(), id);
        return Result.ok();
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (Long) auth.getPrincipal();
    }
}
