package com.aicontentfactory.infrastructure.publish;

import com.aicontentfactory.common.enums.PlatformType;
import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.publish.service.PublishPlatformAdapter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 发布平台适配器工厂。
 * 自动注入所有 PublishPlatformAdapter 实现，按 PlatformType 构建路由表。
 */
@Slf4j
@Component
public class PublishAdapterFactory {

    private final Map<PlatformType, PublishPlatformAdapter> adapterMap;

    public PublishAdapterFactory(List<PublishPlatformAdapter> adapters) {
        this.adapterMap = adapters.stream()
                .collect(Collectors.toMap(PublishPlatformAdapter::getPlatformType, Function.identity()));
        log.info("PublishAdapterFactory 已加载 {} 个平台适配器: {}", adapterMap.size(), adapterMap.keySet());
    }

    /**
     * 根据平台类型获取适配器。
     */
    public PublishPlatformAdapter getAdapter(PlatformType platformType) {
        PublishPlatformAdapter adapter = adapterMap.get(platformType);
        if (adapter == null) {
            throw new BizException(ErrorCode.PUBLISH_FAILED, "未找到平台适配器: " + platformType.getCode());
        }
        return adapter;
    }
}
