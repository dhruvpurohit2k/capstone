package com.accenture.dhruv.healthdekho.recommendation.model;

import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.product.model.InsuranceProduct;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "policy_recommendations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "recommendation_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @Column(name = "customer_goal", length = 500)
    private String customerGoal;

    @Column(name = "customer_age", nullable = false)
    private int customerAge;

    @Column(name = "recommendation_reason", nullable = false, columnDefinition = "text")
    private String recommendationReason;

    @Column(name = "suitability_description", columnDefinition = "text")
    private String suitabilityDescription;

    @Column(name = "ai_model", length = 100)
    private String aiModel;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public PolicyRecommendation(Customer customer, InsuranceProduct product, String customerGoal, int customerAge,
                                String recommendationReason, String suitabilityDescription, String aiModel) {
        this.customer = customer;
        this.product = product;
        this.customerGoal = customerGoal;
        this.customerAge = customerAge;
        this.recommendationReason = recommendationReason;
        this.suitabilityDescription = suitabilityDescription;
        this.aiModel = aiModel;
    }
}
