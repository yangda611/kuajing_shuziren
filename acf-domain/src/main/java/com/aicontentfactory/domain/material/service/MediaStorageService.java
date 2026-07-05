package com.aicontentfactory.domain.material.service;

/**
 * 媒体存储服务。
 * 未来可替换为 S3 / MinIO / OSS，而不影响上层业务。
 */
public interface MediaStorageService {

    /**
     * 存储结果。
     */
    record StoredMedia(String relativeUrl, String absolutePath) {}

    StoredMedia store(String category, String originalFilename, byte[] content);

    default void delete(String relativeUrl) {
        // optional
    }
}
