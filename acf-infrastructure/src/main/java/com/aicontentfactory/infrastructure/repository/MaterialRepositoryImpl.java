package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 素材仓储实现。
 */
@Repository
@RequiredArgsConstructor
@Slf4j
public class MaterialRepositoryImpl implements MaterialRepository {

    private static final String OFFICIAL_CACHE_PREFIX = "cache:material:official:";
    private static final Duration OFFICIAL_CACHE_TTL = Duration.ofMinutes(10);
    private static final TypeReference<List<MaterialDO>> MATERIAL_LIST_TYPE = new TypeReference<>() {
    };

    private final MaterialMapper materialMapper;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;

    @Override
    public Optional<Material> findById(Long id) {
        MaterialDO materialDO = materialMapper.selectById(id);
        return Optional.ofNullable(materialDO).map(this::toDomain);
    }

    @Override
    public List<Material> findByUserIdAndType(Long userId, String type) {
        LambdaQueryWrapper<MaterialDO> query = new LambdaQueryWrapper<MaterialDO>()
                .eq(MaterialDO::getOwnerUserId, userId)
                .eq(MaterialDO::getScope, "USER");
        if (type != null && !type.isBlank()) {
            query.eq(MaterialDO::getType, type);
        }
        query.orderByDesc(MaterialDO::getCreateTime);
        return materialMapper.selectList(query).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<Material> findByUserId(Long userId) {
        return findByUserIdAndType(userId, null);
    }

    @Override
    public List<Material> findVisible(Long userId, String scope, String type, String category) {
        if (isOfficialOnlyQuery(scope)) {
            Optional<List<Material>> cached = readOfficialCache(type, category);
            if (cached.isPresent()) {
                return cached.get();
            }
        }
        LambdaQueryWrapper<MaterialDO> query = new LambdaQueryWrapper<MaterialDO>();
        if (scope != null && !scope.isBlank()) {
            query.eq(MaterialDO::getScope, scope.trim().toUpperCase());
        } else {
            query.in(MaterialDO::getScope, "OFFICIAL", "USER");
        }
        query.and(wrapper -> wrapper
                .eq(MaterialDO::getScope, "OFFICIAL")
                .eq(MaterialDO::getStatus, "ONLINE")
                .or()
                .eq(MaterialDO::getScope, "USER")
                .eq(MaterialDO::getOwnerUserId, userId));
        if (type != null && !type.isBlank()) {
            query.eq(MaterialDO::getType, type.trim().toUpperCase());
        }
        if (category != null && !category.isBlank()) {
            query.eq(MaterialDO::getCategory, category.trim());
        }
        query.orderByAsc(MaterialDO::getSortOrder).orderByDesc(MaterialDO::getCreateTime);
        List<MaterialDO> rows = materialMapper.selectList(query);
        if (isOfficialOnlyQuery(scope)) {
            writeOfficialCache(type, category, rows);
        }
        return rows.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<Material> findAdmin(String scope, String type, String category, Long ownerUserId, String status) {
        LambdaQueryWrapper<MaterialDO> query = new LambdaQueryWrapper<MaterialDO>();
        if (scope != null && !scope.isBlank()) {
            query.eq(MaterialDO::getScope, scope.trim().toUpperCase());
        }
        if (type != null && !type.isBlank()) {
            query.eq(MaterialDO::getType, type.trim().toUpperCase());
        }
        if (category != null && !category.isBlank()) {
            query.eq(MaterialDO::getCategory, category.trim());
        }
        if (ownerUserId != null) {
            query.eq(MaterialDO::getOwnerUserId, ownerUserId);
        }
        if (status != null && !status.isBlank()) {
            query.eq(MaterialDO::getStatus, status.trim().toUpperCase());
        }
        query.orderByAsc(MaterialDO::getSortOrder).orderByDesc(MaterialDO::getCreateTime);
        return materialMapper.selectList(query).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public long countUserMaterials(Long userId, String type) {
        LambdaQueryWrapper<MaterialDO> query = new LambdaQueryWrapper<MaterialDO>()
                .eq(MaterialDO::getScope, "USER")
                .eq(MaterialDO::getOwnerUserId, userId);
        if (type != null && !type.isBlank()) {
            query.eq(MaterialDO::getType, type.trim().toUpperCase());
        }
        return materialMapper.selectCount(query);
    }

    @Override
    public Optional<Material> findByEtagAndScope(String etag, String scope) {
        if (etag == null || etag.isBlank()) {
            return Optional.empty();
        }
        LambdaQueryWrapper<MaterialDO> query = new LambdaQueryWrapper<MaterialDO>()
                .eq(MaterialDO::getEtag, etag)
                .eq(MaterialDO::getScope, scope);
        query.last("LIMIT 1");
        return Optional.ofNullable(materialMapper.selectOne(query)).map(this::toDomain);
    }

    @Override
    public Optional<Material> findByStorageKeyAndScope(String storageKey, String scope) {
        if (storageKey == null || storageKey.isBlank()) {
            return Optional.empty();
        }
        LambdaQueryWrapper<MaterialDO> query = new LambdaQueryWrapper<MaterialDO>()
                .eq(MaterialDO::getStorageKey, storageKey)
                .eq(MaterialDO::getScope, scope);
        query.last("LIMIT 1");
        return Optional.ofNullable(materialMapper.selectOne(query)).map(this::toDomain);
    }

    @Override
    public Material save(Material material) {
        MaterialDO materialDO = toDO(material);
        if (material.getId() == null) {
            materialMapper.insert(materialDO);
        } else {
            materialMapper.updateById(materialDO);
        }
        invalidateOfficialCacheIfNeeded(material);
        return toDomain(materialDO);
    }

    @Override
    public void delete(Long id) {
        findById(id).ifPresent(this::invalidateOfficialCacheIfNeeded);
        materialMapper.delete(new LambdaUpdateWrapper<MaterialDO>().eq(MaterialDO::getId, id));
    }

    private Optional<List<Material>> readOfficialCache(String type, String category) {
        StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
        if (redisTemplate == null) {
            return Optional.empty();
        }
        try {
            String json = redisTemplate.opsForValue().get(officialCacheKey(type, category));
            if (json == null || json.isBlank()) {
                return Optional.empty();
            }
            List<MaterialDO> rows = objectMapper.readValue(json, MATERIAL_LIST_TYPE);
            return Optional.of(rows.stream().map(this::toDomain).collect(Collectors.toList()));
        } catch (Exception e) {
            log.debug("Official material cache read skipped: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private void writeOfficialCache(String type, String category, List<MaterialDO> rows) {
        StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
        if (redisTemplate == null) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(officialCacheKey(type, category),
                    objectMapper.writeValueAsString(rows), OFFICIAL_CACHE_TTL);
        } catch (Exception e) {
            log.debug("Official material cache write skipped: {}", e.getMessage());
        }
    }

    private void invalidateOfficialCacheIfNeeded(Material material) {
        if (material == null || !"OFFICIAL".equalsIgnoreCase(material.getScope())) {
            return;
        }
        StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
        if (redisTemplate == null) {
            return;
        }
        try {
            var keys = redisTemplate.keys(OFFICIAL_CACHE_PREFIX + "*");
            if (keys == null || keys.isEmpty()) {
                return;
            }
            for (String key : keys) {
                redisTemplate.delete(key);
            }
        } catch (Exception e) {
            log.debug("Official material cache invalidation skipped: {}", e.getMessage());
        }
    }

    private boolean isOfficialOnlyQuery(String scope) {
        return scope != null && "OFFICIAL".equalsIgnoreCase(scope.trim());
    }

    private String officialCacheKey(String type, String category) {
        String normalizedType = type == null || type.isBlank() ? "ALL" : type.trim().toUpperCase();
        String normalizedCategory = category == null || category.isBlank() ? "ALL" : category.trim();
        return OFFICIAL_CACHE_PREFIX + normalizedType + ":" + normalizedCategory;
    }

    private Material toDomain(MaterialDO d) {
        return Material.builder()
                .id(d.getId())
                .userId(d.getUserId())
                .ownerUserId(d.getOwnerUserId())
                .type(d.getType())
                .scope(d.getScope())
                .category(d.getCategory())
                .displayName(d.getDisplayName())
                .url(d.getUrl())
                .storageKey(d.getStorageKey())
                .bucket(d.getBucket())
                .sizeBytes(d.getSizeBytes())
                .etag(d.getEtag())
                .mimeType(d.getMimeType())
                .thumbnailUrl(d.getThumbnailUrl())
                .status(d.getStatus())
                .sortOrder(d.getSortOrder())
                .tags(d.getTags())
                .durationSeconds(d.getDurationSeconds())
                .expireTime(d.getExpireTime())
                .createTime(d.getCreateTime())
                .updateTime(d.getUpdateTime())
                .deleted(d.getDeleted() != null && d.getDeleted() == 1)
                .build();
    }

    private MaterialDO toDO(Material material) {
        MaterialDO d = new MaterialDO();
        d.setId(material.getId());
        d.setUserId(material.getUserId());
        d.setOwnerUserId(material.getOwnerUserId());
        d.setType(material.getType());
        d.setScope(material.getScope());
        d.setCategory(material.getCategory());
        d.setDisplayName(material.getDisplayName());
        d.setUrl(material.getUrl());
        d.setStorageKey(material.getStorageKey());
        d.setBucket(material.getBucket());
        d.setSizeBytes(material.getSizeBytes());
        d.setEtag(material.getEtag());
        d.setMimeType(material.getMimeType());
        d.setThumbnailUrl(material.getThumbnailUrl());
        d.setStatus(material.getStatus());
        d.setSortOrder(material.getSortOrder());
        d.setTags(material.getTags());
        d.setDurationSeconds(material.getDurationSeconds());
        d.setExpireTime(material.getExpireTime());
        return d;
    }
}
