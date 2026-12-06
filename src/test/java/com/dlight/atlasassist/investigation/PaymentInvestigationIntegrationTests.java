package com.dlight.atlasassist.investigation;

import com.dlight.atlasassist.AbstractIntegrationTest;
import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.investigation.repository.PaymentInvestigationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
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
    private PaymentInvestigationRepository investigationRepository;

    @BeforeEach
    void setUp() {
        // No need to deleteAll() here! @Transactional handles cleanup.
        // We just seed the accounts for the test.
        accountRepository.saveAndFlush(
                new Account(Tenant.TENANT_A, "ACC-001", "John Doe", "KES")
        );

        accountRepository.saveAndFlush(
                new Account(Tenant.TENANT_B, "ACC-002", "Jane Doe", "KES")
        );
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

        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                investigationRepository.countByTenant(Tenant.TENANT_A)
        );
    }

    @Test
    void shouldReturnExistingInvestigationForRepeatedRequests() throws Exception {
        // First request
        String firstResponse = investigate("ACC-001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Second request (Retry)
        String secondResponse = investigate("ACC-001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Assert they are the EXACT SAME record
        org.junit.jupiter.api.Assertions.assertEquals(firstResponse, secondResponse);

        // Assert only ONE record was saved in the DB
        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                investigationRepository.countByTenant(Tenant.TENANT_A)
        );
    }

    @Test
    void shouldReturnConflictWhenPayloadChangesForSameReference() throws Exception {
        // First request
        investigate("ACC-001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isOk());

        // Second request with same reference but DIFFERENT account (ACC-002 belongs to Tenant B,
        // so let's use a new account for Tenant A to test the conflict)
        accountRepository.saveAndFlush(
                new Account(Tenant.TENANT_A, "ACC-003", "Alice Smith", "KES")
        );

        investigate("ACC-003", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isConflict());
    }

    @Test
    void shouldNotAllowTenantAToInvestigateTenantBAccount() throws Exception {
        investigate("ACC-002", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isNotFound());

        org.junit.jupiter.api.Assertions.assertEquals(
                0,
                investigationRepository.countByTenant(Tenant.TENANT_A)
        );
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

        org.junit.jupiter.api.Assertions.assertEquals(
                6,
                investigationRepository.countByTenant(Tenant.TENANT_A)
        );
    }

    @Test
    void shouldReturn400WhenAccountNumberIsBlank() throws Exception {
        investigate(" ", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400WhenPaymentReferenceIsBlank() throws Exception {
        investigate("ACC-001", " ")
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400WhenPaymentReferenceExceedsMaximumLength() throws Exception {
        // The DTO limits this to 150, so 151 will trigger a 400 Bad Request
        String longReference = "A".repeat(151);

        investigate("ACC-001", longReference)
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldNotPersistInvestigationWhenAccountDoesNotExist() throws Exception {
        investigate("UNKNOWN-001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isNotFound());

        org.junit.jupiter.api.Assertions.assertEquals(
                0,
                investigationRepository.countByTenant(Tenant.TENANT_A)
        );
    }
}