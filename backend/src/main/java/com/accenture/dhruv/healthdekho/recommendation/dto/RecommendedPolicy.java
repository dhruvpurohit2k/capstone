package com.accenture.dhruv.healthdekho.recommendation.dto;

import com.accenture.dhruv.healthdekho.product.model.PremiumFrequency;

import java.math.BigDecimal;

public record RecommendedPolicy(
        Long recommendationId,
        Long productId,
        String productCode,
        String policyName,
        String policyType,
        int termYears,
        BigDecimal sumInsured,
        PremiumFrequency premiumFrequency,
        BigDecimal premiumAmount,
        String reason,
        String suitabilityDescription) {
}
