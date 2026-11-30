package com.accenture.dhruv.healthdekho.recommendation.service;

import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.ApiException;
import com.accenture.dhruv.healthdekho.exception.UnauthenticatedException;
import com.accenture.dhruv.healthdekho.policy.dto.AvailablePolicyResponse;
import com.accenture.dhruv.healthdekho.product.model.InsuranceProduct;
import com.accenture.dhruv.healthdekho.product.repository.InsuranceProductRepository;
import com.accenture.dhruv.healthdekho.recommendation.dto.RecommendationRequest;
import com.accenture.dhruv.healthdekho.recommendation.dto.RecommendationResponse;
import com.accenture.dhruv.healthdekho.recommendation.dto.RecommendedPolicy;
import com.accenture.dhruv.healthdekho.recommendation.model.PolicyRecommendation;
import com.accenture.dhruv.healthdekho.recommendation.repository.PolicyRecommendationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PolicyRecommendationService {

    private final CustomerRepository customers;
    private final InsuranceProductRepository products;
    private final PolicyRecommendationRepository recommendations;
    private final RecommendationModel model;
    private final TransactionTemplate transactions;

    public PolicyRecommendationService(CustomerRepository customers, InsuranceProductRepository products,
                                       PolicyRecommendationRepository recommendations,
                                       RecommendationModel model, TransactionTemplate transactions) {
        this.customers = customers;
        this.products = products;
        this.recommendations = recommendations;
        this.model = model;
        this.transactions = transactions;
    }

    public RecommendationResponse recommend(long customerId, RecommendationRequest input) {
        if (input.dateOfBirth() == null && input.preferredTermMonths() == null
                && !StringUtils.hasText(input.insuranceGoals()) && !StringUtils.hasText(input.preferredPolicyType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "preferences", "Fill in at least one recommendation field");
        }
        var customer = customers.findById(customerId)
                .orElseThrow(() -> new UnauthenticatedException("Authorization", "A customer account is required"));
        LocalDate birthDate = customer.getDateOfBirth();
        LocalDate today = LocalDate.now();
        if (birthDate.isAfter(today) || (input.dateOfBirth() != null && !input.dateOfBirth().equals(birthDate))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "dateOfBirth", "Use the date of birth on your account");
        }
        int age = Period.between(birthDate, today).getYears();
        var catalog = eligibleProducts(customerId, age).stream()
                .map(product -> new AvailablePolicyResponse(product.getId(), product.getProductCode(),
                        product.getPolicyName(), product.getPolicyType(), product.getTermYears(),
                        product.getSumInsured(), product.getPremiumFrequency(), product.getPremiumAmount()))
                .toList();
        if (catalog.isEmpty()) return new RecommendationResponse(age, List.of());

        Set<Long> offeredIds = catalog.stream().map(AvailablePolicyResponse::productId).collect(Collectors.toSet());
        var choices = model.recommend(age, input.insuranceGoals(), input.preferredTermMonths(), input.preferredPolicyType(), catalog);
        if (choices.isEmpty()) return new RecommendationResponse(age, List.of());

        return transactions.execute(status -> {
            var available = eligibleProducts(customerId, age).stream()
                    .filter(product -> offeredIds.contains(product.getId()))
                    .collect(Collectors.toMap(InsuranceProduct::getId, Function.identity()));
            List<RecommendedPolicy> results = new ArrayList<>();
            Set<Long> seen = new HashSet<>();
            for (var choice : choices) {
                if (results.size() == 5) break;
                if (choice == null || choice.productId() == null || !StringUtils.hasText(choice.reason())
                        || choice.reason().length() > 600 || !StringUtils.hasText(choice.suitabilityDescription())
                        || choice.suitabilityDescription().length() > 300) {
                    continue;
                }
                InsuranceProduct product = available.get(choice.productId());
                if (product == null || !seen.add(product.getId())) continue;

                var recommendation = recommendations.save(new PolicyRecommendation(customer, product,
                        input.insuranceGoals(), age, choice.reason().strip().replace("₹", "Rs."), choice.suitabilityDescription().strip(),
                        model.auditModelName()));
                results.add(new RecommendedPolicy(recommendation.getId(), product.getId(), product.getProductCode(),
                        product.getPolicyName(), product.getPolicyType(), product.getTermYears(), product.getSumInsured(),
                        product.getPremiumFrequency(), product.getPremiumAmount(),
                        recommendation.getRecommendationReason(), recommendation.getSuitabilityDescription().strip().replace("₹", "Rs.")));
            }
            return new RecommendationResponse(age, results);
        });
    }

    private List<InsuranceProduct> eligibleProducts(long customerId, int age) {
        return products.findAvailableForCustomer(customerId).stream()
                .filter(product -> product.acceptsEntryAge(age))
                .toList();
    }
}
