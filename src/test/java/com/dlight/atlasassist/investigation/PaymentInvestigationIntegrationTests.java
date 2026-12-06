package com.dlight.atlasassist.investigation;

import com.dlight.atlasassist.AbstractIntegrationTest;
import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Transactional // Rolls back DB after each test automatically
class PaymentInvestigationIntegrationTests extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        // Seed accounts and flush to ensure they are in the DB
        accountRepository.save(
                new Account(Tenant.TENANT_A, "ACC-001", "John Doe", "KES")
        );

        accountRepository.save(
                new Account(Tenant.TENANT_B, "ACC-002", "Jane Doe", "KES")
        );
        entityManager.flush();
    }

    private ResultActions investigate(String accountNumber, String paymentReference)
            throws Exception {

        String requestBody = """
                {
                    "accountNumber": "%s",
                    "paymentReference": "%s"
                }
                """.formatted(accountNumber, paymentReference);

        return mockMvc.perform(post("/api/payment-investigations")
                .header("Authorization", "Bearer tenant-a-demo-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    private int investigationCount(Tenant tenant) {
        // Flush pending JPA inserts so the raw JDBC count (same test transaction) can see them
        entityManager.flush();
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payment_investigations WHERE tenant = ?",
                Integer.class,
                tenant.name()
        );
    }

    @Test
    void shouldReturnTokenWhenPaymentIsApplied() throws Exception {
        investigate("ACC-001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("APPLIED"))
                .andExpect(jsonPath("$.paymentToken").value("MOCK-TOKEN-001"))
                .andExpect(jsonPath("$.supportCaseEligible").value(false));
    }

    @Test
    void shouldAllowCaseWhenAppliedPaymentHasNoToken() throws Exception {
        investigate("ACC-001", "PAY-APPLIED-NO-TOKEN-001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("APPLIED"))
                .andExpect(jsonPath("$.paymentToken").doesNotExist())
                .andExpect(jsonPath("$.supportCaseEligible").value(true));
    }

    @Test
    void shouldAdviseWaitingWhenPaymentIsPending() throws Exception {
        investigate("ACC-001", "PAY-PENDING-001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("PENDING"))
                .andExpect(jsonPath("$.supportCaseEligible").value(false))
                .andExpect(jsonPath("$.recommendation").value(
                        "Payment is still pending. Advise the customer to wait before retrying."
                ));
    }

    @Test
    void shouldAllowCaseWhenPaymentIsReversed() throws Exception {
        investigate("ACC-001", "PAY-REVERSED-001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("REVERSED"))
                .andExpect(jsonPath("$.supportCaseEligible").value(true));
    }

    @Test
    void shouldAllowCaseWhenPaymentIsNotFound() throws Exception {
        investigate("ACC-001", "PAY-NOT-FOUND-001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("NOT_FOUND"))
                .andExpect(jsonPath("$.supportCaseEligible").value(true));
    }

    @Test
    void shouldReturn503AndPersistInvestigationWhenProviderIsUnavailable() throws Exception {
        investigate("ACC-001", "PAY-UNAVAILABLE-001")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.outcome").value("PROVIDER_UNAVAILABLE"))
                .andExpect(jsonPath("$.supportCaseEligible").value(false));

        org.junit.jupiter.api.Assertions.assertEquals(1, investigationCount(Tenant.TENANT_A));
    }

    @Test
    void shouldCreateNewInvestigationForRepeatedRequests() throws Exception {
        investigate("ACC-001", "PAY-APPLIED-TOKEN-001").andExpect(status().isOk());
        investigate("ACC-001", "PAY-APPLIED-TOKEN-001").andExpect(status().isOk());

        // Must be 2 because investigations are point-in-time and not cached
        org.junit.jupiter.api.Assertions.assertEquals(2, investigationCount(Tenant.TENANT_A));
    }

    @Test
    void shouldNotAllowTenantAToInvestigateTenantBAccount() throws Exception {
        investigate("ACC-002", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isNotFound());

        org.junit.jupiter.api.Assertions.assertEquals(0, investigationCount(Tenant.TENANT_A));
    }

    @Test
    void shouldReturn404WhenAccountDoesNotExist() throws Exception {
        investigate("UNKNOWN-001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldPersistInvestigationForEveryProviderOutcome() throws Exception {
        investigate("ACC-001", "PAY-APPLIED-TOKEN-001").andExpect(status().isOk());
        investigate("ACC-001", "PAY-APPLIED-NO-TOKEN-001").andExpect(status().isOk());
        investigate("ACC-001", "PAY-PENDING-001").andExpect(status().isOk());
        investigate("ACC-001", "PAY-REVERSED-001").andExpect(status().isOk());
        investigate("ACC-001", "PAY-NOT-FOUND-001").andExpect(status().isOk());
        investigate("ACC-001", "PAY-UNAVAILABLE-001").andExpect(status().isServiceUnavailable());

        org.junit.jupiter.api.Assertions.assertEquals(6, investigationCount(Tenant.TENANT_A));
    }

    @Test
    void shouldReturn400WhenAccountNumberIsBlank() throws Exception {
        investigate(" ", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400WhenAccountNumberFormatIsInvalid() throws Exception {
        investigate("ACC@001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.accountNumber")
                        .value("invalid account number format"));
    }

    @Test
    void shouldInvestigateLowercaseAccountNumber() throws Exception {
        investigate("acc-001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("ACC-001"))
                .andExpect(jsonPath("$.outcome").value("APPLIED"));
    }

    @Test
    void shouldReturn400WhenPaymentReferenceIsBlank() throws Exception {
        investigate("ACC-001", " ")
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400WhenPaymentReferenceExceedsMaximumLength() throws Exception {
        String longReference = "A".repeat(151);
        investigate("ACC-001", longReference)
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldNotPersistInvestigationWhenAccountDoesNotExist() throws Exception {
        investigate("UNKNOWN-001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isNotFound());

        org.junit.jupiter.api.Assertions.assertEquals(0, investigationCount(Tenant.TENANT_A));
    }

    @Test
    void shouldNotRevealPaymentBelongingToAnotherAccount() throws Exception {
        // PAY-APPLIED-TOKEN-002 must belong to ACC-002 in the mock fixtures
        investigate("ACC-001", "PAY-APPLIED-TOKEN-002")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("NOT_FOUND"))
                .andExpect(jsonPath("$.paymentToken").doesNotExist());
    }
}