package com.aicontentfactory.infrastructure.config;

import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import com.aicontentfactory.domain.avatar.repository.AvatarProfileRepository;
import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Order(1)
@Component
@RequiredArgsConstructor
public class OfficialMaterialInitializer implements ApplicationRunner {

    private static final Long OFFICIAL_USER_ID = 0L;
    private static final String BUCKET = "ip-agent";
    private static final String BASE_URL = "https://d2b592239f983d53390e6bce12d659c2.r2.cloudflarestorage.com/ip-agent";

    private final MaterialRepository materialRepository;
    private final AvatarProfileRepository avatarProfileRepository;
    private final JdbcTemplate jdbcTemplate;

    @Value("${APP_ROLE:api}")
    private String appRole;

    @Override
    public void run(ApplicationArguments args) {
        if (!"api".equalsIgnoreCase(appRole)) {
            log.info("Official material seed skipped for appRole={}", appRole);
            return;
        }
        cleanupDuplicateOfficialMaterials();
        List<OfficialSeed> seeds = List.of(
                new OfficialSeed("1971497040500695040-1758876507-output.mp4", "女性生活方式 01", "女性生活方式", 10, 7494676L, "55c37682838dc3e1ca1630081c9f5b83", 1),
                new OfficialSeed("2067150530266955776-1781682095-output.mp4", "女性生活方式 02", "女性生活方式", 9, 7228148L, "8ae9c50ec8d9a496d5815fbdaaf286dd", 2),
                new OfficialSeed("2070425208243159040-1782462819-output.mp4", "女性生活方式 03", "女性生活方式", 8, 6560707L, "4275fd1be96156978907038e4c6d90f1", 5),
                new OfficialSeed("2068976631662333952-1782117451-output.mp4", "女性商务办公 01", "女性商务办公", 9, 7585604L, "d79c21dd71212d699f93f3da2a71117c", 3),
                new OfficialSeed("2069343080980926464-1782204827-output.mp4", "女性商务办公 02", "女性商务办公", 11, 8855390L, "620bb03281248fc19afcc8c06448721b", 4),
                new OfficialSeed("2070430706988167168-1782464131-output.mp4", "女性商务办公 03", "女性商务办公", 10, 7463326L, "5e5cf502f3d7763d17b22cffdfb9dbec", 6),
                new OfficialSeed("2070437375197528064-1782465719-output (1).mp4", "男性商务专业 01", "男性商务专业", 11, 8411120L, "773dfcfe5e8d935d2d8978eae09df15b", 7),
                new OfficialSeed("2071520729179615232-1782724012-output.mp4", "男性商务专业 02", "男性商务专业", 12, 9299115L, "1c540dc1b03be34054f5f6af119b4010", 8),
                new OfficialSeed("2072898044491669504-1783052387-output.mp4", "男性商务专业 03", "男性商务专业", 6, 2498161L, "d28b6b3443924eeffeab1f99067cf9a0", 11),
                new OfficialSeed("2072247309110267904-1782897248-output.mp4", "国风传统 01", "国风传统", 13, 10604210L, "84b59bec7792be305120c2978b01f434", 10)
        );

        List<AvatarProfile> officialProfiles = avatarProfileRepository.findByUserId(OFFICIAL_USER_ID);
        for (OfficialSeed seed : seeds) {
            Material material = materialRepository.findByEtagAndScope(seed.etag(), "OFFICIAL")
                    .orElseGet(() -> materialRepository.save(Material.builder()
                            .userId(OFFICIAL_USER_ID)
                            .ownerUserId(OFFICIAL_USER_ID)
                            .type("VIDEO")
                            .scope("OFFICIAL")
                            .category(seed.category())
                            .displayName(seed.name())
                            .url(BASE_URL + "/" + seed.key())
                            .storageKey(seed.key())
                            .bucket(BUCKET)
                            .sizeBytes(seed.sizeBytes())
                            .etag(seed.etag())
                            .mimeType("video/mp4")
                            .status("ONLINE")
                            .sortOrder(seed.sortOrder())
                            .durationSeconds(seed.durationSeconds())
                            .deleted(false)
                            .build()));
            boolean hasProfile = officialProfiles.stream()
                    .anyMatch(profile -> material.getId().equals(profile.getSourceMaterialId()));
            if (!hasProfile) {
                avatarProfileRepository.save(AvatarProfile.builder()
                        .userId(OFFICIAL_USER_ID)
                        .name(seed.name())
                        .sourceMaterialId(material.getId())
                        .provider("material-template")
                        .providerAvatarId(seed.key())
                        .status("READY")
                        .build());
            }
        }
        log.info("Official material seed checked: count={}", seeds.size());
    }

    private void cleanupDuplicateOfficialMaterials() {
        try {
            String databaseProductName;
            try (var connection = jdbcTemplate.getDataSource().getConnection()) {
                databaseProductName = connection.getMetaData().getDatabaseProductName();
            }
            String normalizedDatabaseName = databaseProductName == null ? "" : databaseProductName.toLowerCase();
            if (!normalizedDatabaseName.contains("mysql") && !normalizedDatabaseName.contains("mariadb")) {
                log.debug("Official material duplicate cleanup skipped for database={}", databaseProductName);
                return;
            }
            int removedProfiles = jdbcTemplate.update("""
                    UPDATE t_avatar_profile ap
                    JOIN t_material m ON ap.source_material_id = m.id
                    JOIN (
                        SELECT MIN(id) AS keep_id, etag
                        FROM t_material
                        WHERE deleted = 0 AND scope = 'OFFICIAL' AND etag IS NOT NULL AND etag <> ''
                        GROUP BY etag
                        HAVING COUNT(*) > 1
                    ) d ON m.etag = d.etag AND m.id <> d.keep_id
                    SET ap.deleted = 1
                    WHERE ap.deleted = 0
                      AND ap.user_id = 0
                      AND ap.provider = 'material-template'
                    """);
            int removedMaterials = jdbcTemplate.update("""
                    UPDATE t_material m
                    JOIN (
                        SELECT MIN(id) AS keep_id, etag
                        FROM t_material
                        WHERE deleted = 0 AND scope = 'OFFICIAL' AND etag IS NOT NULL AND etag <> ''
                        GROUP BY etag
                        HAVING COUNT(*) > 1
                    ) d ON m.etag = d.etag AND m.id <> d.keep_id
                    SET m.deleted = 1
                    WHERE m.deleted = 0 AND m.scope = 'OFFICIAL'
                    """);
            if (removedMaterials > 0 || removedProfiles > 0) {
                log.info("Official material duplicates cleaned: materials={}, profiles={}",
                        removedMaterials, removedProfiles);
            }
        } catch (Exception e) {
            log.warn("Official material duplicate cleanup skipped: {}", e.getMessage());
        }
    }

    private record OfficialSeed(String key, String name, String category, Integer durationSeconds,
                                Long sizeBytes, String etag, Integer sortOrder) {
    }
}
