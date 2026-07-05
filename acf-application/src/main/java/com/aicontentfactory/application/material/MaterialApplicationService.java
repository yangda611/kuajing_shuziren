package com.aicontentfactory.application.material;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import com.aicontentfactory.domain.material.service.MediaStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 素材应用服务。
 */
@Service
@RequiredArgsConstructor
public class MaterialApplicationService {

    private static final long MAX_AUDIO_SIZE_BYTES = 15L * 1024 * 1024;
    private static final int MIN_AUDIO_SECONDS = 10;
    private static final int MAX_AUDIO_SECONDS = 60;

    private final MaterialRepository materialRepository;
    private final MediaStorageService mediaStorageService;

    @Transactional
    public Material upload(Long userId, String type, MultipartFile file, Integer durationSeconds) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请上传文件");
        }
        if (type == null || type.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请指定素材类型");
        }

        String normalizedType = type.trim().toUpperCase();
        if ("AUDIO".equals(normalizedType)) {
            if (file.getSize() > MAX_AUDIO_SIZE_BYTES) {
                throw new BizException(ErrorCode.PARAM_INVALID, "音频文件不能大于15MB");
            }
            if (durationSeconds == null) {
                throw new BizException(ErrorCode.PARAM_INVALID, "请提供音频时长");
            }
            if (durationSeconds < MIN_AUDIO_SECONDS || durationSeconds > MAX_AUDIO_SECONDS) {
                throw new BizException(ErrorCode.PARAM_INVALID, "音频时长需在10秒到60秒之间");
            }
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "文件读取失败");
        }

        MediaStorageService.StoredMedia stored = mediaStorageService.store(type, file.getOriginalFilename(), bytes);
        Material material = Material.create(userId, normalizedType, stored.relativeUrl(), durationSeconds);
        return materialRepository.save(material);
    }

    public List<Material> list(Long userId, String type) {
        if (type == null || type.isBlank()) {
            return materialRepository.findByUserId(userId);
        }
        return materialRepository.findByUserIdAndType(userId, type.trim().toUpperCase());
    }

    public Material getById(Long userId, Long id) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.MATERIAL_NOT_FOUND));
        if (!material.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        return material;
    }
}
