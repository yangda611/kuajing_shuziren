package com.aicontentfactory.interfaces.material;

import com.aicontentfactory.application.material.MaterialApplicationService;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.interfaces.material.dto.MaterialVO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 素材接口。
 */
@RestController
@RequestMapping("/api/material")
@RequiredArgsConstructor
public class MaterialController {

    private final MaterialApplicationService materialApplicationService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<MaterialVO> upload(@RequestParam("file") MultipartFile file,
                                     @RequestParam("type") String type,
                                     @RequestParam(value = "durationSeconds", required = false) Integer durationSeconds) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();
        Material material = materialApplicationService.upload(userId, type, file, durationSeconds);
        return Result.ok(MaterialVO.from(material));
    }

    @GetMapping("/list")
    public Result<List<MaterialVO>> list(@RequestParam(value = "type", required = false) String type) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();
        List<Material> materials = materialApplicationService.list(userId, type);
        return Result.ok(materials.stream().map(MaterialVO::from).collect(Collectors.toList()));
    }
}
