package com.dlight.atlasassist.account;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional // Rolls back database changes after each test automatically
class AccountIntegrationTests {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("atlas_assist_test")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Test
    void shouldReturn401WhenNoTokenIsProvided() throws Exception {
        // This proves the endpoint is secure by default
        mockMvc.perform(get("/api/accounts/ACC-001")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @Test
    void shouldReturnAccountForAuthenticatedTenant() throws Exception {

        accountRepository.saveAndFlush(
                new Account(
                        Tenant.TENANT_A,
                        "ACC-001",
                        "John Doe",
                        "KES"
                )
        );

        mockMvc.perform(get("/api/accounts/ACC-001")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("ACC-001"))
                .andExpect(jsonPath("$.customerName").value("John Doe"))
                .andExpect(jsonPath("$.currency").value("KES"))
                // Ensure we never leak the internal tenant ID to the client
                .andExpect(jsonPath("$.tenant").doesNotExist());
    }

    @Test
    void shouldReturn404WhenAccountDoesNotExist() throws Exception {

        mockMvc.perform(get("/api/accounts/UNKNOWN-001")
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.detail").value("Account not found"));
    }

    @Test
    void shouldNotAllowTenantAToAccessTenantBAccount() throws Exception {

        // Create an account for Tenant B
        accountRepository.saveAndFlush(
                new Account(
                        Tenant.TENANT_B,
                        "ACC-002",
                        "Jane Doe",
                        "KES"
                )
        );

        // Attempt to access it using Tenant A's token
        mockMvc.perform(get("/api/accounts/ACC-002")
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isNotFound()); // Returns 404, not 403 (prevents enumeration)
    }

    @Test
    void shouldAllowTenantBToAccessItsOwnAccount() throws Exception {

        accountRepository.saveAndFlush(
                new Account(
                        Tenant.TENANT_B,
                        "ACC-003",
                        "Jane Doe",
                        "KES"
                )
        );

        mockMvc.perform(get("/api/accounts/ACC-003")
                        .header("Authorization", "Bearer tenant-b-demo-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("ACC-003"))
                .andExpect(jsonPath("$.customerName").value("Jane Doe"));
    }
}