package com.aicontentfactory.infrastructure.material;

import com.aicontentfactory.domain.material.service.MediaStorageService;
import com.aicontentfactory.infrastructure.config.R2StorageProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.http.apache.ProxyConfiguration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Component
@ConditionalOnProperty(name = "media.storage.provider", havingValue = "r2")
public class R2MediaStorageService implements MediaStorageService {

    private final R2StorageProperties properties;
    private final S3Client s3Client;
    private final S3Presigner presigner;

    public R2MediaStorageService(R2StorageProperties properties) {
        this.properties = properties;
        AwsBasicCredentials credentials = AwsBasicCredentials.create(
                require(properties.getAccessKeyId(), "R2 access key is missing"),
                require(properties.getSecretAccessKey(), "R2 secret key is missing"));
        URI endpoint = URI.create(require(properties.getEndpoint(), "R2 endpoint is missing"));
        this.s3Client = S3Client.builder()
                .endpointOverride(endpoint)
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(credentials))
                .httpClientBuilder(ApacheHttpClient.builder()
                        .proxyConfiguration(ProxyConfiguration.builder()
                                .useEnvironmentVariableValues(false)
                                .useSystemPropertyValues(false)
                                .build())
                        .useIdleConnectionReaper(true))
                .serviceConfiguration(c -> c.chunkedEncodingEnabled(false).pathStyleAccessEnabled(true))
                .build();
        this.presigner = S3Presigner.builder()
                .endpointOverride(endpoint)
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(credentials))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Override
    public StoredMedia store(String category, String originalFilename, byte[] content) {
        return store(category, originalFilename, content, resolveMimeType(originalFilename));
    }

    @Override
    public StoredMedia store(String storageKey, String originalFilename, byte[] content, String mimeType) {
        String key = normalizeKey(storageKey);
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(require(properties.getBucket(), "R2 bucket is missing"))
                .key(key)
                .contentLength((long) content.length)
                .contentType(mimeType)
                .build();
        String etag = s3Client.putObject(request, RequestBody.fromBytes(content)).eTag();
        String url = objectReference(key);
        log.info("Media stored in R2: bucket={}, key={}, size={}", properties.getBucket(), key, content.length);
        return new StoredMedia(url, null, key, properties.getBucket(), content.length, stripQuotes(etag), mimeType);
    }

    @Override
    public String temporaryUrl(String storageKey, String fallbackUrl) {
        if (storageKey == null || storageKey.isBlank()) {
            return fallbackUrl;
        }
        if (properties.getPublicBaseUrl() != null && !properties.getPublicBaseUrl().isBlank()) {
            return joinUrl(properties.getPublicBaseUrl(), storageKey);
        }
        GetObjectRequest get = GetObjectRequest.builder()
                .bucket(properties.getBucket())
                .key(storageKey)
                .build();
        GetObjectPresignRequest request = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(properties.getPresignMinutes() != null
                        ? properties.getPresignMinutes() : 60))
                .getObjectRequest(get)
                .build();
        return presigner.presignGetObject(request).url().toString();
    }

    @Override
    public void delete(String storageKey, String fallbackUrl) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(properties.getBucket())
                .key(storageKey)
                .build());
    }

    @Override
    public List<StoredObject> listObjects(String prefix) {
        String normalizedPrefix = prefix == null ? "" : prefix.replace("\\", "/").replaceAll("^/+", "");
        List<StoredObject> objects = new ArrayList<>();
        String continuationToken = null;
        do {
            ListObjectsV2Request request = ListObjectsV2Request.builder()
                    .bucket(properties.getBucket())
                    .prefix(normalizedPrefix)
                    .continuationToken(continuationToken)
                    .build();
            var response = s3Client.listObjectsV2(request);
            for (S3Object object : response.contents()) {
                if (!object.key().toLowerCase(Locale.ROOT).endsWith(".mp4")) {
                    continue;
                }
                objects.add(new StoredObject(object.key(), properties.getBucket(), object.size(),
                        stripQuotes(object.eTag()), resolveMimeType(object.key())));
            }
            continuationToken = response.nextContinuationToken();
        } while (continuationToken != null && !continuationToken.isBlank());
        return objects;
    }

    private String objectReference(String key) {
        return "r2://" + require(properties.getBucket(), "R2 bucket is missing") + "/" + key;
    }

    private String normalizeKey(String key) {
        return key == null || key.isBlank() ? "misc/upload.bin" : key.replace("\\", "/").replaceAll("^/+", "");
    }

    private String resolveMimeType(String originalFilename) {
        String ext = "";
        if (originalFilename != null) {
            int idx = originalFilename.lastIndexOf('.');
            if (idx >= 0) {
                ext = originalFilename.substring(idx).toLowerCase(Locale.ROOT);
            }
        }
        return switch (ext) {
            case ".mp4", ".m4v" -> "video/mp4";
            case ".webm" -> "video/webm";
            case ".mp3" -> "audio/mpeg";
            case ".wav" -> "audio/wav";
            case ".m4a" -> "audio/mp4";
            case ".jpg", ".jpeg" -> "image/jpeg";
            case ".png" -> "image/png";
            case ".webp" -> "image/webp";
            default -> "application/octet-stream";
        };
    }

    private String joinUrl(String prefix, String key) {
        String left = prefix.endsWith("/") ? prefix.substring(0, prefix.length() - 1) : prefix;
        String right = key.startsWith("/") ? key.substring(1) : key;
        return left + "/" + right;
    }

    private String stripQuotes(String value) {
        return value == null ? null : value.replace("\"", "");
    }

    private String require(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(message);
        }
        return value;
    }
}
