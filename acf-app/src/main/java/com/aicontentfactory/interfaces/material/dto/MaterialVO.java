package com.aicontentfactory.interfaces.material.dto;

import com.aicontentfactory.domain.material.model.Material;
import lombok.Value;

@Value(staticConstructor = "of")
public class MaterialVO {
    Long id;
    Long userId;
    Long ownerUserId;
    String type;
    String scope;
    String category;
    String displayName;
    String url;
    String storageKey;
    String bucket;
    Long sizeBytes;
    String etag;
    String mimeType;
    String thumbnailUrl;
    String status;
    Integer sortOrder;
    String tags;
    Integer durationSeconds;
    String expireTime;
    String createTime;

    public static MaterialVO from(Material material) {
        return MaterialVO.of(
                material.getId(),
                material.getUserId(),
                material.getOwnerUserId(),
                material.getType(),
                material.getScope(),
                material.getCategory(),
                material.getDisplayName(),
                material.getUrl(),
                material.getStorageKey(),
                material.getBucket(),
                material.getSizeBytes(),
                material.getEtag(),
                material.getMimeType(),
                material.getThumbnailUrl(),
                material.getStatus(),
                material.getSortOrder(),
                material.getTags(),
                material.getDurationSeconds(),
                material.getExpireTime() != null ? material.getExpireTime().toString() : null,
                material.getCreateTime() != null ? material.getCreateTime().toString() : null
        );
    }
}
