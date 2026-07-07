package com.aicontentfactory.application.material;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.model.MaterialQuota;
import com.aicontentfactory.domain.material.repository.MaterialQuotaRepository;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import com.aicontentfactory.domain.material.service.MediaStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialApplicationService {

    private static final long MAX_MEDIA_SIZE_BYTES = 15L * 1024 * 1024;
    private static final int MIN_AUDIO_SECONDS = 10;
    private static final int MAX_AUDIO_SECONDS = 60;
    private static final int MAX_VIDEO_SECONDS = 20;

    private final MaterialRepository materialRepository;
    private final MaterialQuotaRepository materialQuotaRepository;
    private final MediaStorageService mediaStorageService;

    @Transactional
    public Material upload(Long userId, String type, MultipartFile file, Integer durationSeconds) {
        return uploadUser(userId, type, null, null, null, file, durationSeconds);
    }

    @Transactional
    public Material uploadUser(Long userId, String type, String category, String displayName,
                               String tags, MultipartFile file, Integer clientDurationSeconds) {
        UploadPayload payload = prepareUpload(type, file, clientDurationSeconds);
        checkQuota(userId, payload.normalizedType());
        String storageKey = buildUserStorageKey(userId, payload.normalizedType(), payload.extension());
        Material material = storeMaterial(userId, userId, "USER", payload.normalizedType(), category,
                displayName, tags, storageKey, file.getOriginalFilename(), payload);
        log.info("User material uploaded: userId={}, materialId={}, type={}, key={}",
                userId, material.getId(), payload.normalizedType(), material.getStorageKey());
        return withAccessUrls(material);
    }

    @Transactional
    public Material uploadOfficial(String category, String displayName, String tags,
                                   MultipartFile file, Integer clientDurationSeconds) {
        UploadPayload payload = prepareUpload("VIDEO", file, clientDurationSeconds);
        String normalizedCategory = normalizeCategory(category);
        String storageKey = "official/video/" + normalizedCategory + "/" + UUID.randomUUID().toString().replace("-", "") + ".mp4";
        Material material = storeMaterial(0L, 0L, "OFFICIAL", "VIDEO", normalizedCategory,
                displayName, tags, storageKey, file.getOriginalFilename(), payload);
        log.info("Official material uploaded: materialId={}, category={}, key={}",
                material.getId(), normalizedCategory, material.getStorageKey());
        return withAccessUrls(material);
    }

    public List<Material> list(Long userId, String type) {
        return listVisible(userId, null, type, null);
    }

    public List<Material> listVisible(Long userId, String scope, String type, String category) {
        return materialRepository.findVisible(userId, normalizeScope(scope), normalizeTypeOrNull(type), category)
                .stream().map(this::withAccessUrls).toList();
    }

    public List<Material> listAdmin(String scope, String type, String category, Long ownerUserId, String status) {
        return materialRepository.findAdmin(normalizeScope(scope), normalizeTypeOrNull(type), category, ownerUserId, status)
                .stream().map(this::withAccessUrls).toList();
    }

    @Transactional
    public List<Material> syncOfficialVideosFromStorage(String prefix, String category, String tags) {
        String normalizedCategory = normalizeCategory(category);
        List<Material> imported = new ArrayList<>();
        for (MediaStorageService.StoredObject object : mediaStorageService.listObjects(normalizePrefix(prefix))) {
            if (materialRepository.findByStorageKeyAndScope(object.storageKey(), "OFFICIAL").isPresent()) {
                continue;
            }
            if (materialRepository.findByEtagAndScope(object.etag(), "OFFICIAL").isPresent()) {
                continue;
            }
            Material material = Material.builder()
                    .userId(0L)
                    .ownerUserId(0L)
                    .type("VIDEO")
                    .scope("OFFICIAL")
                    .category(normalizedCategory)
                    .displayName(displayNameFromKey(object.storageKey()))
                    .url(storageReference(object.bucket(), object.storageKey()))
                    .storageKey(object.storageKey())
                    .bucket(object.bucket())
                    .sizeBytes(object.sizeBytes())
                    .etag(object.etag())
                    .mimeType(object.mimeType())
                    .status("DRAFT")
                    .sortOrder(0)
                    .tags(tags)
                    .deleted(false)
                    .build();
            imported.add(withAccessUrls(materialRepository.save(material)));
        }
        log.info("Official material sync finished: prefix={}, imported={}", prefix, imported.size());
        return imported;
    }

    public Material getById(Long userId, Long id) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.MATERIAL_NOT_FOUND));
        if (!material.isOfficial() && !userId.equals(material.getOwnerUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        return withAccessUrls(material);
    }

    public MaterialQuota getQuota(Long userId) {
        return materialQuotaRepository.findByUserId(userId)
                .orElseGet(() -> materialQuotaRepository.save(MaterialQuota.emptyFor(userId)));
    }

    public MaterialUsage getUsage(Long userId) {
        MaterialQuota quota = getQuota(userId);
        long usedVideos = materialRepository.countUserMaterials(userId, "VIDEO");
        long usedAudios = materialRepository.countUserMaterials(userId, "AUDIO");
        return new MaterialUsage(quota.getAvatarVideoLimit(), quota.getAudioLimit(), usedVideos, usedAudios);
    }

    @Transactional
    public MaterialQuota adjustQuota(Long userId, Integer avatarVideoLimit, Integer audioLimit) {
        MaterialQuota quota = getQuota(userId).withLimits(avatarVideoLimit, audioLimit);
        return materialQuotaRepository.save(quota);
    }

    @Transactional
    public void deleteOwn(Long userId, Long id) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.MATERIAL_NOT_FOUND));
        if (material.isOfficial() || !userId.equals(material.getOwnerUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        mediaStorageService.delete(material.getStorageKey(), material.getUrl());
        materialRepository.delete(id);
    }

    @Transactional
    public void adminDelete(List<Long> ids) {
        for (Long id : ids) {
            materialRepository.findById(id).ifPresent(material -> {
                mediaStorageService.delete(material.getStorageKey(), material.getUrl());
                materialRepository.delete(id);
            });
        }
    }

    @Transactional
    public Material adminUpdate(Long id, String displayName, String category, String tags,
                                String status, Integer sortOrder, Long ownerUserId) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.MATERIAL_NOT_FOUND));
        Material updated = Material.builder()
                .id(material.getId())
                .userId(ownerUserId != null ? ownerUserId : material.getUserId())
                .ownerUserId(ownerUserId != null ? ownerUserId : material.getOwnerUserId())
                .type(material.getType())
                .scope(material.getScope())
                .category(category != null ? category : material.getCategory())
                .displayName(displayName != null ? displayName : material.getDisplayName())
                .url(material.getUrl())
                .storageKey(material.getStorageKey())
                .bucket(material.getBucket())
                .sizeBytes(material.getSizeBytes())
                .etag(material.getEtag())
                .mimeType(material.getMimeType())
                .thumbnailUrl(material.getThumbnailUrl())
                .status(status != null ? status.trim().toUpperCase(Locale.ROOT) : material.getStatus())
                .sortOrder(sortOrder != null ? sortOrder : material.getSortOrder())
                .tags(tags != null ? tags : material.getTags())
                .durationSeconds(material.getDurationSeconds())
                .expireTime(material.getExpireTime())
                .createTime(material.getCreateTime())
                .updateTime(material.getUpdateTime())
                .deleted(material.getDeleted())
                .build();
        return withAccessUrls(materialRepository.save(updated));
    }

    @Transactional
    public List<Material> adminBatchUpdateStatus(List<Long> ids, String status) {
        String normalizedStatus = normalizeStatus(status);
        List<Material> updated = new ArrayList<>();
        for (Long id : ids == null ? List.<Long>of() : ids) {
            materialRepository.findById(id).ifPresent(material -> updated.add(withAccessUrls(materialRepository.save(Material.builder()
                    .id(material.getId())
                    .userId(material.getUserId())
                    .ownerUserId(material.getOwnerUserId())
                    .type(material.getType())
                    .scope(material.getScope())
                    .category(material.getCategory())
                    .displayName(material.getDisplayName())
                    .url(material.getUrl())
                    .storageKey(material.getStorageKey())
                    .bucket(material.getBucket())
                    .sizeBytes(material.getSizeBytes())
                    .etag(material.getEtag())
                    .mimeType(material.getMimeType())
                    .thumbnailUrl(material.getThumbnailUrl())
                    .status(normalizedStatus)
                    .sortOrder(material.getSortOrder())
                    .tags(material.getTags())
                    .durationSeconds(material.getDurationSeconds())
                    .expireTime(material.getExpireTime())
                    .createTime(material.getCreateTime())
                    .updateTime(material.getUpdateTime())
                    .deleted(material.getDeleted())
                    .build()))));
        }
        return updated;
    }

    @Transactional
    public Material adminReplaceFile(Long id, MultipartFile file, Integer clientDurationSeconds) {
        Material material = materialRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.MATERIAL_NOT_FOUND));
        UploadPayload payload = prepareUpload(material.getType(), file, clientDurationSeconds);
        String storageKey = material.isOfficial()
                ? "official/" + folderForType(material.getType()) + "/" + normalizeCategory(material.getCategory()) + "/"
                + UUID.randomUUID().toString().replace("-", "") + payload.extension()
                : buildUserStorageKey(material.getOwnerUserId(), material.getType(), payload.extension());
        StoredPayload stored = storePayload(storageKey, file.getOriginalFilename(), payload);
        mediaStorageService.delete(material.getStorageKey(), material.getUrl());
        Material updated = Material.builder()
                .id(material.getId())
                .userId(material.getUserId())
                .ownerUserId(material.getOwnerUserId())
                .type(material.getType())
                .scope(material.getScope())
                .category(material.getCategory())
                .displayName(material.getDisplayName())
                .url(stored.media().relativeUrl())
                .storageKey(stored.media().storageKey())
                .bucket(stored.media().bucket())
                .sizeBytes(stored.media().sizeBytes())
                .etag(stored.media().etag())
                .mimeType(stored.media().mimeType())
                .thumbnailUrl(stored.thumbnailUrl())
                .status(material.getStatus())
                .sortOrder(material.getSortOrder())
                .tags(material.getTags())
                .durationSeconds(payload.durationSeconds())
                .expireTime(material.getExpireTime())
                .createTime(material.getCreateTime())
                .updateTime(material.getUpdateTime())
                .deleted(material.getDeleted())
                .build();
        return withAccessUrls(materialRepository.save(updated));
    }

    public String resolveAccessUrl(Material material) {
        return mediaStorageService.temporaryUrl(material.getStorageKey(), material.getUrl());
    }

    private Material storeMaterial(Long userId, Long ownerUserId, String scope, String type, String category,
                                   String displayName, String tags, String storageKey, String originalFilename,
                                   UploadPayload payload) {
        StoredPayload storedPayload = storePayload(storageKey, originalFilename, payload);
        MediaStorageService.StoredMedia stored = storedPayload.media();
        Material material = Material.userUpload(ownerUserId, type, category,
                displayNameOrDefault(displayName, originalFilename, type),
                stored.relativeUrl(), stored.storageKey(), stored.bucket(),
                stored.sizeBytes(), stored.etag(), stored.mimeType(), storedPayload.thumbnailUrl(), payload.durationSeconds());
        material = Material.builder()
                .id(material.getId())
                .userId(userId)
                .ownerUserId(ownerUserId)
                .type(type)
                .scope(scope)
                .category(category)
                .displayName(material.getDisplayName())
                .url(material.getUrl())
                .storageKey(material.getStorageKey())
                .bucket(material.getBucket())
                .sizeBytes(material.getSizeBytes())
                .etag(material.getEtag())
                .mimeType(material.getMimeType())
                .thumbnailUrl(storedPayload.thumbnailUrl())
                .status("ONLINE")
                .sortOrder(0)
                .tags(tags)
                .durationSeconds(payload.durationSeconds())
                .deleted(false)
                .build();
        return materialRepository.save(material);
    }

    private StoredPayload storePayload(String storageKey, String originalFilename, UploadPayload payload) {
        MediaStorageService.StoredMedia stored = mediaStorageService.store(
                storageKey, outputFilename(originalFilename, payload.extension()), payload.bytes(), payload.mimeType());
        String thumbnailUrl = null;
        if (payload.thumbnailBytes() != null) {
            MediaStorageService.StoredMedia thumbnail = mediaStorageService.store(
                    stored.storageKey() + ".jpg", "thumbnail.jpg", payload.thumbnailBytes(), "image/jpeg");
            thumbnailUrl = thumbnail.storageKey();
        }
        return new StoredPayload(stored, thumbnailUrl);
    }

    private String storageReference(String bucket, String storageKey) {
        if (bucket != null && !bucket.isBlank()) {
            return "r2://" + bucket + "/" + storageKey;
        }
        return storageKey;
    }

    private UploadPayload prepareUpload(String type, MultipartFile file, Integer clientDurationSeconds) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请上传文件");
        }
        String normalizedType = normalizeType(type);
        try {
            byte[] bytes = file.getBytes();
            if ("AUDIO".equals(normalizedType)) {
                validateAudio(file, clientDurationSeconds);
                return new UploadPayload(normalizedType, bytes, null, clientDurationSeconds,
                        extension(file.getOriginalFilename(), ".mp3"), mimeType(file.getOriginalFilename(), "audio/mpeg"));
            }
            if ("VIDEO".equals(normalizedType)) {
                return prepareVideo(file.getOriginalFilename(), bytes);
            }
            throw new BizException(ErrorCode.PARAM_INVALID, "暂不支持该素材类型");
        } catch (IOException e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "文件读取失败");
        }
    }

    private void validateAudio(MultipartFile file, Integer durationSeconds) {
        if (file.getSize() > MAX_MEDIA_SIZE_BYTES) {
            throw new BizException(ErrorCode.PARAM_INVALID, "音频文件不能大于15MB");
        }
        if (durationSeconds == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请提供音频时长");
        }
        if (durationSeconds < MIN_AUDIO_SECONDS || durationSeconds > MAX_AUDIO_SECONDS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "音频时长需在10秒到60秒之间");
        }
    }

    private UploadPayload prepareVideo(String originalFilename, byte[] bytes) {
        Path input = null;
        Path output = null;
        Path thumbnail = null;
        try {
            input = Files.createTempFile("acf-video-in-", extension(originalFilename, ".mp4"));
            output = Files.createTempFile("acf-video-out-", ".mp4");
            thumbnail = Files.createTempFile("acf-video-thumb-", ".jpg");
            Files.write(input, bytes);
            double duration = probeDurationSeconds(input);
            if (duration > MAX_VIDEO_SECONDS + 0.2) {
                run("ffmpeg", "-y", "-i", input.toString(), "-t", String.valueOf(MAX_VIDEO_SECONDS),
                        "-vf", "scale=720:-2", "-c:v", "libx264", "-preset", "veryfast",
                        "-b:v", "5200k", "-c:a", "aac", "-b:a", "128k", output.toString());
            } else if (bytes.length > MAX_MEDIA_SIZE_BYTES) {
                run("ffmpeg", "-y", "-i", input.toString(), "-vf", "scale=720:-2",
                        "-c:v", "libx264", "-preset", "veryfast", "-b:v", "5200k",
                        "-c:a", "aac", "-b:a", "128k", output.toString());
            } else {
                Files.copy(input, output, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            if (Files.size(output) > MAX_MEDIA_SIZE_BYTES) {
                run("ffmpeg", "-y", "-i", output.toString(), "-vf", "scale=540:-2",
                        "-c:v", "libx264", "-preset", "veryfast", "-b:v", "3500k",
                        "-c:a", "aac", "-b:a", "96k", input.toString());
                Files.copy(input, output, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            long finalSize = Files.size(output);
            double finalDuration = Math.min(probeDurationSeconds(output), MAX_VIDEO_SECONDS);
            if (finalDuration > MAX_VIDEO_SECONDS + 0.2) {
                throw new BizException(ErrorCode.PARAM_INVALID, "视频时长不能超过20秒");
            }
            if (finalSize > MAX_MEDIA_SIZE_BYTES) {
                throw new BizException(ErrorCode.PARAM_INVALID, "视频压缩后仍超过15MB，请上传更短的视频");
            }
            run("ffmpeg", "-y", "-ss", "0.5", "-i", output.toString(), "-frames:v", "1",
                    "-vf", "scale=360:-2", thumbnail.toString());
            byte[] thumbnailBytes = Files.exists(thumbnail) && Files.size(thumbnail) > 0 ? Files.readAllBytes(thumbnail) : null;
            return new UploadPayload("VIDEO", Files.readAllBytes(output), thumbnailBytes,
                    (int) Math.round(finalDuration), ".mp4", "video/mp4");
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            if (bytes.length <= MAX_MEDIA_SIZE_BYTES) {
                return new UploadPayload("VIDEO", bytes, null, null,
                        extension(originalFilename, ".mp4"), mimeType(originalFilename, "video/mp4"));
            }
            throw new BizException(ErrorCode.PARAM_INVALID, "视频处理失败，请确认已安装 ffmpeg 并上传20秒内视频");
        } finally {
            deleteTemp(input);
            deleteTemp(output);
            deleteTemp(thumbnail);
        }
    }

    private void checkQuota(Long userId, String type) {
        MaterialUsage usage = getUsage(userId);
        if ("VIDEO".equals(type) && usage.avatarVideosUsed() >= usage.avatarVideoLimit()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "自定义数字人额度不足，请联系管理员增加额度");
        }
        if ("AUDIO".equals(type) && usage.audiosUsed() >= usage.audioLimit()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "音频素材额度不足，请联系管理员增加额度");
        }
    }

    private Material withAccessUrls(Material material) {
        return Material.builder()
                .id(material.getId())
                .userId(material.getUserId())
                .ownerUserId(material.getOwnerUserId())
                .type(material.getType())
                .scope(material.getScope())
                .category(material.getCategory())
                .displayName(material.getDisplayName())
                .url(mediaStorageService.temporaryUrl(material.getStorageKey(), material.getUrl()))
                .storageKey(material.getStorageKey())
                .bucket(material.getBucket())
                .sizeBytes(material.getSizeBytes())
                .etag(material.getEtag())
                .mimeType(material.getMimeType())
                .thumbnailUrl(resolveThumbnailUrl(material.getThumbnailUrl()))
                .status(material.getStatus())
                .sortOrder(material.getSortOrder())
                .tags(material.getTags())
                .durationSeconds(material.getDurationSeconds())
                .expireTime(material.getExpireTime())
                .createTime(material.getCreateTime())
                .updateTime(material.getUpdateTime())
                .deleted(material.getDeleted())
                .build();
    }

    private double probeDurationSeconds(Path path) throws IOException, InterruptedException {
        Process process = new ProcessBuilder("ffprobe", "-v", "error", "-show_entries",
                "format=duration", "-of", "default=noprint_wrappers=1:nokey=1", path.toString())
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes()).trim();
        if (process.waitFor() != 0 || output.isBlank()) {
            throw new IOException("ffprobe failed");
        }
        return Double.parseDouble(output);
    }

    private String resolveThumbnailUrl(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        if (value.startsWith("http://") || value.startsWith("https://") || value.startsWith("/")) {
            return value;
        }
        return mediaStorageService.temporaryUrl(value, value);
    }

    private void run(String... command) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes());
        if (process.waitFor() != 0) {
            throw new IOException("Command failed: " + String.join(" ", command) + "\n" + output);
        }
    }

    private String buildUserStorageKey(Long userId, String type, String extension) {
        String folder = "VIDEO".equals(type) ? "video" : "audio";
        return "users/" + userId + "/" + folder + "/" + UUID.randomUUID().toString().replace("-", "") + extension;
    }

    private String normalizeType(String type) {
        String value = normalizeTypeOrNull(type);
        if (value == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请指定素材类型");
        }
        return value;
    }

    private String normalizeTypeOrNull(String type) {
        return type == null || type.isBlank() ? null : type.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeScope(String scope) {
        return scope == null || scope.isBlank() ? null : scope.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeCategory(String category) {
        return category == null || category.isBlank() ? "未分类" : category.trim();
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请指定素材状态");
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!List.of("DRAFT", "ONLINE", "OFFLINE").contains(normalized)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "不支持的素材状态");
        }
        return normalized;
    }

    private String folderForType(String type) {
        return "AUDIO".equalsIgnoreCase(type) ? "audio" : "video";
    }

    private String displayNameOrDefault(String displayName, String originalFilename, String type) {
        if (displayName != null && !displayName.isBlank()) {
            return displayName.trim();
        }
        if (originalFilename != null && !originalFilename.isBlank()) {
            int idx = originalFilename.lastIndexOf('.');
            return idx > 0 ? originalFilename.substring(0, idx) : originalFilename;
        }
        return "VIDEO".equals(type) ? "数字人视频" : "音频素材";
    }

    private String outputFilename(String originalFilename, String extension) {
        String base = displayNameOrDefault(null, originalFilename, "VIDEO");
        return base + extension;
    }

    private String normalizePrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return "";
        }
        return prefix.trim().replace("\\", "/").replaceAll("^/+", "");
    }

    private String displayNameFromKey(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return "数字人视频";
        }
        String fileName = storageKey.replace("\\", "/");
        int slash = fileName.lastIndexOf('/');
        if (slash >= 0) {
            fileName = fileName.substring(slash + 1);
        }
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private String extension(String originalFilename, String fallback) {
        if (originalFilename == null) {
            return fallback;
        }
        int idx = originalFilename.lastIndexOf('.');
        return idx >= 0 ? originalFilename.substring(idx).toLowerCase(Locale.ROOT) : fallback;
    }

    private String mimeType(String originalFilename, String fallback) {
        return switch (extension(originalFilename, "")) {
            case ".mp4", ".m4v" -> "video/mp4";
            case ".webm" -> "video/webm";
            case ".mp3" -> "audio/mpeg";
            case ".wav" -> "audio/wav";
            case ".m4a" -> "audio/mp4";
            default -> fallback;
        };
    }

    private void deleteTemp(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private record UploadPayload(String normalizedType, byte[] bytes, byte[] thumbnailBytes,
                                 Integer durationSeconds, String extension, String mimeType) {
    }

    private record StoredPayload(MediaStorageService.StoredMedia media, String thumbnailUrl) {
    }

    public record MaterialUsage(Integer avatarVideoLimit, Integer audioLimit, Long avatarVideosUsed, Long audiosUsed) {
    }
}
