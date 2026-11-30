package com.accenture.dhruv.healthdekho.auth.service;

import com.accenture.dhruv.healthdekho.auth.dto.LoginRequest;
import com.accenture.dhruv.healthdekho.auth.dto.LoginResponse;
import com.accenture.dhruv.healthdekho.config.JwtConfig;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.UnauthenticatedException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final String INVALID_CREDENTIALS = "Invalid email or password";
    private static final String INVALID_CONFIGURATION =
            "CUSTOMER_PASSWORD_HASHES must be a JSON object mapping unique customer emails to bcrypt hashes";
    private static final Pattern BCRYPT_HASH = Pattern.compile("\\$2[aby]\\$(?:0[4-9]|[12][0-9]|3[01])\\$[./A-Za-z0-9]{53}");

    private final CustomerRepository customers;
    private final Map<String, String> passwordHashes;
    private final PasswordEncoder passwords;
    private final JwtConfig jwt;
    private final String dummyHash;

    public AuthService(CustomerRepository customers, PasswordEncoder passwords, JwtConfig jwt, ObjectMapper mapper,
                       @Value("${app.auth.customer-password-hashes}") String configuredHashes,
                       @Value("${app.auth.admin-email}") String adminEmail,
                       @Value("${app.auth.admin-password}") String adminPassword) {
        this.customers = customers;
        this.passwords = passwords;
        this.jwt = jwt;
        this.passwordHashes = configurePasswordHashes(mapper, configuredHashes, adminEmail, adminPassword);
        this.dummyHash = passwords.encode("unused");
    }

    public long authenticate(LoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new UnauthenticatedException("credentials", INVALID_CREDENTIALS);
        }
        String email = normalizeEmail(request.email());
        String hash = passwordHashes.get(email);
        if (!passwords.matches(request.password(), hash == null ? dummyHash : hash) || hash == null) {
            throw new UnauthenticatedException("credentials", INVALID_CREDENTIALS);
        }
        var customer = customers.findByEmail(email)
                .orElseThrow(() -> new UnauthenticatedException("credentials", INVALID_CREDENTIALS));
        return customer.getId();
    }

    public LoginResponse refresh(String refreshToken) {
        var customer = jwt.getRefreshCustomerId(refreshToken)
                .flatMap(customers::findById)
                .filter(account -> passwordHashes.containsKey(normalizeEmail(account.getEmail())))
                .orElseThrow(() -> new UnauthenticatedException("session", "Session expired. Sign in again."));
        return new LoginResponse(jwt.createToken(customer.getId()), "Bearer");
    }

    private Map<String, String> configurePasswordHashes(ObjectMapper mapper, String configuredHashes,
                                                         String adminEmail, String adminPassword) {
        if (adminEmail.isBlank() != adminPassword.isBlank()) {
            throw new IllegalArgumentException("Set INSURANCE_ADMIN_EMAIL and INSURANCE_ADMIN_PASSWORD together");
        }
        if (adminPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("INSURANCE_ADMIN_PASSWORD must fit within 72 UTF-8 bytes");
        }

        var hashes = new HashMap<>(readPasswordHashes(mapper, configuredHashes));
        if (!adminEmail.isBlank()) {
            hashes.put(normalizeEmail(adminEmail), passwords.encode(adminPassword));
        }
        return Map.copyOf(hashes);
    }

    private static Map<String, String> readPasswordHashes(ObjectMapper mapper, String configuredHashes) {
        if (configuredHashes.isBlank()) {
            return Map.of();
        }

        Map<String, String> supplied;
        try {
            supplied = mapper.readerFor(new TypeReference<Map<String, String>>() {})
                    .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readValue(configuredHashes);
        } catch (JsonProcessingException invalidJson) {
            throw new IllegalArgumentException(INVALID_CONFIGURATION);
        }
        if (supplied == null) {
            throw new IllegalArgumentException(INVALID_CONFIGURATION);
        }

        Map<String, String> hashes = new HashMap<>();
        supplied.forEach((key, hash) -> {
            String email = normalizeEmail(key);
            if (email.isBlank() || hash == null || !BCRYPT_HASH.matcher(hash).matches()
                    || hashes.putIfAbsent(email, hash) != null) {
                throw new IllegalArgumentException(INVALID_CONFIGURATION);
            }
        });
        return hashes;
    }

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
