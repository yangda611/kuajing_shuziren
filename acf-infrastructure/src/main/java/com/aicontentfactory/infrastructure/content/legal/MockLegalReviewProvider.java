package com.aicontentfactory.infrastructure.content.legal;

import com.aicontentfactory.domain.content.service.LegalReviewProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("test")
public class MockLegalReviewProvider implements LegalReviewProvider {

    @Override
    public LegalReviewResult review(String text) {
        log.info("Mock legal review: textLength={}", text != null ? text.length() : 0);
        return LegalReviewResult.pass("法务审核通过（test mock）");
    }
}
