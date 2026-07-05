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
    private String type;
    private String url;
    private Integer durationSeconds;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Boolean deleted;

    public static Material create(Long userId, String type, String url, Integer durationSeconds) {
        return Material.builder()
                .userId(userId)
                .type(type)
                .url(url)
                .durationSeconds(durationSeconds)
                .deleted(false)
                .build();
    }
}
