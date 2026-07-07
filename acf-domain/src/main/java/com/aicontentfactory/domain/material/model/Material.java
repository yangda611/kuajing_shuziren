package com.aicontentfactory.domain.material.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 素材聚合。
 * 负责承载用户上传的图片、音频、视频等资源元信息。
 */
@Getter
@AllArgsConstructor
@Builder
public class Material {
    private Long id;
    private Long userId;
    private Long ownerUserId;
    private String type;
    private String scope;
    private String category;
    private String displayName;
    private String url;
    private String storageKey;
    private String bucket;
    private Long sizeBytes;
    private String etag;
    private String mimeType;
    private String thumbnailUrl;
    private String status;
    private Integer sortOrder;
    private String tags;
    private Integer durationSeconds;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Boolean deleted;

    public static Material create(Long userId, String type, String url, Integer durationSeconds) {
        return Material.builder()
            .userId(userId)
                .ownerUserId(userId)
                .type(type)
                .scope("USER")
                .url(url)
                .status("ONLINE")
                .sortOrder(0)
                .durationSeconds(durationSeconds)
                .deleted(false)
                .build();
    }

    public static Material userUpload(Long userId, String type, String category, String displayName,
                                      String url, String storageKey, String bucket, Long sizeBytes,
                                      String etag, String mimeType, String thumbnailUrl,
                                      Integer durationSeconds) {
        return Material.builder()
                .userId(userId)
                .ownerUserId(userId)
                .type(type)
                .scope("USER")
                .category(category)
                .displayName(displayName)
                .url(url)
                .storageKey(storageKey)
                .bucket(bucket)
                .sizeBytes(sizeBytes)
                .etag(etag)
                .mimeType(mimeType)
                .thumbnailUrl(thumbnailUrl)
                .status("ONLINE")
                .sortOrder(0)
                .durationSeconds(durationSeconds)
                .deleted(false)
                .build();
    }

    public boolean isOfficial() {
        return "OFFICIAL".equalsIgnoreCase(scope);
    }

    public boolean isOnline() {
        return status == null || "ONLINE".equalsIgnoreCase(status);
    }
}
