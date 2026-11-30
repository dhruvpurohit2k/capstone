package com.accenture.dhruv.healthdekho.premium.service;

import com.accenture.dhruv.healthdekho.premium.dto.PaymentHistoryItem;
import com.accenture.dhruv.healthdekho.premium.repository.PremiumPaymentRepository;
import com.accenture.dhruv.healthdekho.premium.repository.PremiumPaymentRepository.InstallmentPremium;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PremiumPaymentService {

    private final PremiumPaymentRepository repository;

    public PremiumPaymentService(PremiumPaymentRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<PaymentHistoryItem> findHistory(long customerId) {
        return repository.findByCustomerId(customerId).stream()
                .map(payment -> {
                    var installment = payment.getInstallment();
                    return new PaymentHistoryItem(payment.getId(), installment.getId(),
                            installment.getPolicy().getPolicyNumber(), installment.getInstallmentNumber(),
                            payment.getReceiptNumber(), payment.getTransactionReference(), payment.getPaymentDate(),
                            payment.getPremiumPaid(), payment.getPenaltyPaid(), payment.getPaymentMethod());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> findPremiumPaidByInstallment(long policyId) {
        return repository.sumPremiumByInstallment(policyId).stream()
                .collect(Collectors.toMap(InstallmentPremium::getInstallmentId, InstallmentPremium::getPremiumPaid));
    }
}
