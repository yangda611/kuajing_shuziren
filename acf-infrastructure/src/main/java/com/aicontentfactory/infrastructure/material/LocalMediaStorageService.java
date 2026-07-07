package com.aicontentfactory.infrastructure.material;

import com.aicontentfactory.domain.material.service.MediaStorageService;
import com.aicontentfactory.infrastructure.config.LocalStorageProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Component
@ConditionalOnProperty(name = "media.storage.provider", havingValue = "local", matchIfMissing = true)
@RequiredArgsConstructor
public class LocalMediaStorageService implements MediaStorageService {

    private final LocalStorageProperties properties;

    @Override
    public StoredMedia store(String category, String originalFilename, byte[] content) {
        try {
            String safeCategory = normalizeCategory(category);
            String ext = resolveExtension(originalFilename);
            String fileName = UUID.randomUUID().toString().replace("-", "") + ext;
            String datePath = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);

            Path baseDir = Paths.get(properties.getBasePath()).toAbsolutePath().normalize();
            Path targetDir = baseDir.resolve(safeCategory).resolve(datePath);
            Files.createDirectories(targetDir);

            Path targetFile = targetDir.resolve(fileName).normalize();
            Files.write(targetFile, content);

            String storageKey = safeCategory + "/" + datePath + "/" + fileName;
            String relativeUrl = joinUrl(properties.getUrlPrefix(), safeCategory, datePath, fileName);
            log.info("Media stored locally: category={}, path={}, url={}", safeCategory, targetFile, relativeUrl);
            return new StoredMedia(relativeUrl, targetFile.toString(), storageKey, "local",
                    content.length, null, resolveMimeType(originalFilename));
        } catch (IOException e) {
            throw new RuntimeException("File save failed: " + e.getMessage(), e);
        }
    }

    @Override
    public StoredMedia store(String storageKey, String originalFilename, byte[] content, String mimeType) {
        try {
            String key = normalizeCategory(storageKey);
            Path baseDir = Paths.get(properties.getBasePath()).toAbsolutePath().normalize();
            Path targetFile = baseDir.resolve(key).normalize();
            if (!targetFile.startsWith(baseDir)) {
                throw new IllegalArgumentException("Invalid storage key: " + storageKey);
            }
            Files.createDirectories(targetFile.getParent());
            Files.write(targetFile, content);

            String relativeUrl = joinUrl(properties.getUrlPrefix(), key);
            log.info("Media stored locally: key={}, path={}, url={}", key, targetFile, relativeUrl);
            return new StoredMedia(relativeUrl, targetFile.toString(), key, "local",
                    content.length, null, mimeType);
        } catch (IOException e) {
            throw new RuntimeException("File save failed: " + e.getMessage(), e);
        }
    }

    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return "misc";
        }
        return category.trim().toLowerCase(Locale.ROOT).replace("\\", "/");
    }

    private String resolveExtension(String originalFilename) {
        if (originalFilename == null) {
            return "";
        }
        int idx = originalFilename.lastIndexOf('.');
        if (idx < 0) {
            return "";
        }
        return originalFilename.substring(idx).toLowerCase(Locale.ROOT);
    }

    private String resolveMimeType(String originalFilename) {
        return switch (resolveExtension(originalFilename)) {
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

    private String joinUrl(String prefix, String... parts) {
        StringBuilder sb = new StringBuilder();
        if (prefix != null && !prefix.isBlank()) {
            sb.append(prefix.startsWith("/") ? prefix : "/" + prefix);
        }
        for (String part : parts) {
            if (part == null || part.isBlank()) {
                continue;
            }
            if (sb.length() == 0 || sb.charAt(sb.length() - 1) != '/') {
                sb.append('/');
            }
            sb.append(part.replace("\\", "/"));
        }
        return sb.toString();
    }
}
