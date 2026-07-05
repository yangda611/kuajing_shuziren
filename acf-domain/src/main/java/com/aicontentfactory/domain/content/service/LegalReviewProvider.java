package com.aicontentfactory.domain.content.service;

/**
 * 法务审核领域接口。
 * 职责：对改写后文案进行合规性审核。
 */
public interface LegalReviewProvider {

    /**
     * 审核文案。
     *
     * @param text 待审核文案
     * @return 审核结果
     */
    LegalReviewResult review(String text);

    /**
     * 法务审核结果。
     */
    record LegalReviewResult(String status, String comment, String issues) {
        public static final String PASS = "PASS";
        public static final String REJECTED = "REJECTED";

        public static LegalReviewResult pass(String comment) {
            return new LegalReviewResult(PASS, comment, null);
        }

        public static LegalReviewResult rejected(String comment) {
            return new LegalReviewResult(REJECTED, comment, null);
        }

        public static LegalReviewResult rejected(String comment, String issues) {
            return new LegalReviewResult(REJECTED, comment, issues);
        }
    }
}
