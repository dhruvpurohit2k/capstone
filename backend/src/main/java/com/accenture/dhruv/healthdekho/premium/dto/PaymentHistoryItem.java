package com.accenture.dhruv.healthdekho.premium.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PaymentHistoryItem(
        Long paymentId,
        Long installmentId,
        String policyNumber,
        int installmentNumber,
        String receiptNumber,
        String transactionReference,
        LocalDate paymentDate,
        BigDecimal premiumPaid,
        BigDecimal penaltyPaid,
        String paymentMethod) {
}
