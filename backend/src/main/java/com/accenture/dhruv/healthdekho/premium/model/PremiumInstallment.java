package com.accenture.dhruv.healthdekho.premium.model;

import com.accenture.dhruv.healthdekho.policy.model.CustomerPolicy;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Check;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "premium_installments",
        uniqueConstraints = @UniqueConstraint(name = "uk_policy_installment", columnNames = {"policy_id", "installment_number"}))
@Check(constraints = "installment_number > 0 AND grace_period_end_date >= due_date AND premium_amount > 0 "
        + "AND penalty_amount >= 0 AND amount_paid >= 0")
@Getter
@NoArgsConstructor
@Setter
public class PremiumInstallment {

    @Setter(AccessLevel.NONE)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "installment_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private CustomerPolicy policy;

    @Column(name = "installment_number", nullable = false)
    private int installmentNumber;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "grace_period_end_date", nullable = false)
    private LocalDate gracePeriodEndDate;

    @Column(name = "premium_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal scheduledAmount;

    @Column(name = "penalty_amount", precision = 15, scale = 2)
    private BigDecimal assessedPenaltyAmount = BigDecimal.ZERO;

    @Column(name = "amount_paid", precision = 15, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", length = 20)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    public BigDecimal getAssessedPenaltyAmount() {
        return assessedPenaltyAmount == null ? BigDecimal.ZERO : assessedPenaltyAmount;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount == null ? BigDecimal.ZERO : paidAmount;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus == null ? PaymentStatus.PENDING : paymentStatus;
    }
}
