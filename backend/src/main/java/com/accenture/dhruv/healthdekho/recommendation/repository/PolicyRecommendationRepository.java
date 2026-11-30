package com.accenture.dhruv.healthdekho.recommendation.repository;

import com.accenture.dhruv.healthdekho.recommendation.model.PolicyRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyRecommendationRepository extends JpaRepository<PolicyRecommendation, Long> {
}
