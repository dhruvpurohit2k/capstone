package com.accenture.dhruv.healthdekho.product.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Check;

import java.math.BigDecimal;

@Entity
@Table(name = "insurance_products")
@Check(constraints = "premium_amount > 0 AND sum_insured > 0 AND policy_term_years > 0 AND min_entry_age >= 0 AND max_entry_age >= min_entry_age")
@Getter
@NoArgsConstructor
@Setter
public class InsuranceProduct {

    @Setter(AccessLevel.NONE)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "product_id")
    private Long id;

    @Column(name = "product_code", nullable = false, unique = true, length = 30)
    private String productCode;

    @Column(name = "policy_name", nullable = false, length = 150)
    private String policyName;

    @Column(name = "policy_type", nullable = false, length = 50)
    private String policyType;

    @Column(name = "policy_term_years", nullable = false)
    private int termYears;

    @Enumerated(EnumType.STRING)
    @Column(name = "premium_frequency", nullable = false, length = 20)
    private PremiumFrequency premiumFrequency;

    @Column(name = "premium_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal premiumAmount;

    @Column(name = "sum_insured", nullable = false, precision = 15, scale = 2)
    private BigDecimal sumInsured;

    @Column(name = "min_entry_age")
    private Integer minEntryAge;

    @Column(name = "max_entry_age")
    private Integer maxEntryAge;

    @Column(name = "active")
    private Boolean active;

    public boolean isActive() {
        return Boolean.TRUE.equals(active);
    }

    public boolean acceptsEntryAge(int age) {
        return minEntryAge != null && maxEntryAge != null && age >= minEntryAge && age <= maxEntryAge;
    }
}
