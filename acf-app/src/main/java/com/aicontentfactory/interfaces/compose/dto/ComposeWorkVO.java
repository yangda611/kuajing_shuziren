package com.aicontentfactory.interfaces.compose.dto;

import com.aicontentfactory.domain.compose.model.ComposeWork;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * 成片合成作品视图对象。
 */
@Value(staticConstructor = "of")
public class ComposeWorkVO {
    Long id;
    String traceId;
    Long avatarClipId;
    String coverTitle;
    String coverSubtitle;
    String subtitleText;
    String subtitleLanguage;
    Long bgmMaterialId;
    String templateCode;
    Boolean smartClipEnabled;
    String finalVideoUrl;
    String status;
    LocalDateTime expireTime;

    public static ComposeWorkVO from(ComposeWork work) {
        return ComposeWorkVO.of(
                work.getId(),
                work.getTraceId(),
                work.getAvatarClipId(),
                work.getCoverTitle(),
                work.getCoverSubtitle(),
                work.getSubtitleText(),
                work.getSubtitleLanguage(),
                work.getBgmMaterialId(),
                work.getTemplateCode(),
                work.getSmartClipEnabled(),
                work.getFinalVideoUrl(),
                work.getStatus(),
                work.getExpireTime()
        );
    }
}
