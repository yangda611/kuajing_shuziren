package com.aicontentfactory.interfaces.material.dto;

import com.aicontentfactory.domain.material.model.Material;
import lombok.Value;

/**
 * 素材视图对象。
 */
@Value(staticConstructor = "of")
public class MaterialVO {
    Long id;
    Long userId;
    String type;
    String url;
    Integer durationSeconds;
    String expireTime;
    String createTime;

    public static MaterialVO from(Material material) {
        return MaterialVO.of(
                material.getId(),
                material.getUserId(),
                material.getType(),
                material.getUrl(),
                material.getDurationSeconds(),
                material.getExpireTime() != null ? material.getExpireTime().toString() : null,
                material.getCreateTime() != null ? material.getCreateTime().toString() : null
        );
    }
}
