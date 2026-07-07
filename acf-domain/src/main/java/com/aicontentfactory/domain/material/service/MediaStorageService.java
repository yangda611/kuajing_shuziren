package com.aicontentfactory.domain.material.service;

/**
 * 媒体存储服务。
 * 未来可替换为 S3 / MinIO / OSS，而不影响上层业务。
 */
public interface MediaStorageService {

    /**
     * 存储结果。
     */
    record StoredMedia(
            String relativeUrl,
            String absolutePath,
            String storageKey,
            String bucket,
            long sizeBytes,
            String etag,
            String mimeType
    ) {}

    record StoredObject(
            String storageKey,
            String bucket,
            long sizeBytes,
            String etag,
            String mimeType
    ) {}

    StoredMedia store(String category, String originalFilename, byte[] content);

    default StoredMedia store(String storageKey, String originalFilename, byte[] content, String mimeType) {
        return store(storageKey, originalFilename, content);
    }

    default String temporaryUrl(String storageKey, String fallbackUrl) {
        return fallbackUrl;
    }

    default void delete(String storageKey, String fallbackUrl) {
        // optional
    }

    default java.util.List<StoredObject> listObjects(String prefix) {
        return java.util.List.of();
    }
}
