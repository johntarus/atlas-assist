package com.dlight.atlasassist.investigation;

import com.dlight.atlasassist.AbstractIntegrationTest;
import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Not @Transactional: each request runs and commits in its own transaction,
 * exactly as in production, and the tables are cleaned around every test.
 */
class PaymentInvestigationIntegrationTests extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String TENANT_A_TOKEN = "Bearer tenant-a-demo-token";
    private static final String TENANT_B_TOKEN = "Bearer tenant-b-demo-token";

    @BeforeEach
    void setUp() {
        cleanTables();

        accountRepository.save(
                new Account(Tenant.TENANT_A, "ACC-001", "John Doe", "KES")
        );

        accountRepository.save(
                new Account(Tenant.TENANT_B, "ACC-002", "Jane Doe", "KES")
        );
    }

    // Committed rows would otherwise leak into other test classes that share the database.
    @AfterEach
    void tearDown() {
        cleanTables();
    }

    private void cleanTables() {
        JdbcTestUtils.deleteFromTables(
                jdbcTemplate, "support_cases", "payment_investigations", "accounts");
    }

    private ResultActions investigate(String accountNumber, String paymentReference)
            throws Exception {
        return investigate(TENANT_A_TOKEN, accountNumber, paymentReference);
    }

    private ResultActions investigate(String token, String accountNumber, String paymentReference)
            throws Exception {

        String requestBody = """
                {
                    "accountNumber": "%s",
                    "paymentReference": "%s"
                }
                """.formatted(accountNumber, paymentReference);

        return mockMvc.perform(post("/api/payment-investigations")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    private int investigationCount(Tenant tenant) {
        return JdbcTestUtils.countRowsInTableWhere(
                jdbcTemplate, "payment_investigations", "tenant = '" + tenant.name() + "'");
    }

    @Test
    void shouldAllowTenantBToInvestigateItsOwnAccount() throws Exception {
        investigate(TENANT_B_TOKEN, "ACC-002", "PAY-APPLIED-TOKEN-002")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("ACC-002"))
                .andExpect(jsonPath("$.outcome").value("APPLIED"))
                .andExpect(jsonPath("$.paymentToken").value("MOCK-TOKEN-002"));

        org.junit.jupiter.api.Assertions.assertEquals(1, investigationCount(Tenant.TENANT_B));
        org.junit.jupiter.api.Assertions.assertEquals(0, investigationCount(Tenant.TENANT_A));
    }

    @Test
    void shouldNotAllowTenantBToInvestigateTenantAAccount() throws Exception {
        investigate(TENANT_B_TOKEN, "ACC-001", "PAY-APPLIED-TOKEN-001")
                .andExpect(status().isNotFound());

        org.junit.jupiter.api.Assertions.assertEquals(0, investigationCount(Tenant.TENANT_B));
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