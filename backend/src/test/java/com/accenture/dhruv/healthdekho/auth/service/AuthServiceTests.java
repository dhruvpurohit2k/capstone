package com.accenture.dhruv.healthdekho.auth.service;

import com.accenture.dhruv.healthdekho.auth.dto.LoginRequest;
import com.accenture.dhruv.healthdekho.config.JwtConfig;
import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.UnauthenticatedException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceTests {

    private static final String ADMIN_EMAIL = "admin-fixture@example.test";
    private static final String ADMIN_PASSWORD = "fixture-admin-password";
    private static final String OTHER_EMAIL = "another-customer@example.test";

    private final CustomerRepository customers = mock();
    private final ObjectMapper mapper = new ObjectMapper();
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder(4);
    private final JwtConfig jwt = new JwtConfig(mapper, "plain!key", Duration.ofMinutes(15), Duration.ofDays(7), true);

    @Test
    void configuredAdminPasswordSignsInAndRefreshesForTheConfiguredCustomer() {
        var admin = mock(Customer.class);
        when(admin.getId()).thenReturn(42L);
        when(admin.getEmail()).thenReturn(ADMIN_EMAIL);
        when(customers.findByEmail(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
        when(customers.findById(42L)).thenReturn(Optional.of(admin));
        var auth = service("", ADMIN_EMAIL, ADMIN_PASSWORD);

        assertThat(auth.authenticate(new LoginRequest("ADMIN-FIXTURE@example.test", ADMIN_PASSWORD))).isEqualTo(42L);
        String refreshToken = jwt.refreshCookie(42L).getValue();
        assertThat(jwt.getCustomerId(auth.refresh(refreshToken).token())).contains(42L);
    }

    @Test
    void anotherCustomerUsesTheirOwnConfiguredPassword() {
        var other = mock(Customer.class);
        when(other.getId()).thenReturn(43L);
        when(customers.findByEmail(OTHER_EMAIL)).thenReturn(Optional.of(other));
        String configuredHashes = mapper.createObjectNode().put(OTHER_EMAIL, passwords.encode("own-password")).toString();
        var auth = service(configuredHashes, ADMIN_EMAIL, ADMIN_PASSWORD);

        assertThatThrownBy(() -> auth.authenticate(new LoginRequest(OTHER_EMAIL, ADMIN_PASSWORD)))
                .isInstanceOf(UnauthenticatedException.class);
        assertThat(auth.authenticate(new LoginRequest(OTHER_EMAIL, "own-password"))).isEqualTo(43L);
    }

    @Test
    void requiresAnEmailForTheConfiguredAdminPassword() {
        assertThatThrownBy(() -> service("", "", ADMIN_PASSWORD))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("INSURANCE_ADMIN_EMAIL");
    }

    @Test
    void rejectsMalformedOrAmbiguousPasswordConfiguration() {
        String hash = passwords.encode("fixture-password");
        String duplicate = mapper.createObjectNode()
                .put(ADMIN_EMAIL, hash).put("ADMIN-FIXTURE@example.test", hash).toString();

        assertThatThrownBy(() -> service("{", "", "")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CUSTOMER_PASSWORD_HASHES");
        assertThatThrownBy(() -> service(duplicate, "", "")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CUSTOMER_PASSWORD_HASHES");
    }

    @Test
    void rejectsOverlongPasswordsAndRefreshForAMissingCustomer() {
        var auth = service("", ADMIN_EMAIL, ADMIN_PASSWORD);

        assertThatThrownBy(() -> auth.authenticate(new LoginRequest(ADMIN_EMAIL, "é".repeat(37))))
                .isInstanceOf(UnauthenticatedException.class);
        assertThatThrownBy(() -> auth.refresh(jwt.refreshCookie(99L).getValue()))
                .isInstanceOf(UnauthenticatedException.class).hasMessageContaining("Session expired");
    }

    private AuthService service(String configuredHashes, String adminEmail, String adminPassword) {
        return new AuthService(customers, passwords, jwt, mapper, configuredHashes, adminEmail, adminPassword);
    }
}
