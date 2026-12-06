package com.dlight.atlasassist.supportcase;

import com.dlight.atlasassist.AbstractIntegrationTest;
import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.common.events.CaseCreatedEvent;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.investigation.repository.PaymentInvestigationRepository;
import com.dlight.atlasassist.notification.NotificationService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SupportCaseIntegrationTests extends AbstractIntegrationTest {

    @MockitoBean
    private NotificationService notificationService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PaymentInvestigationRepository investigationRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID tenantAEligibleInvestigationId;
    private UUID tenantAIneligibleInvestigationId;
    private UUID tenantBEligibleInvestigationId;

    @BeforeEach
    void setUp() {
        // Children first, to respect the foreign keys.
        JdbcTestUtils.deleteFromTables(
                jdbcTemplate, "support_cases", "payment_investigations", "accounts");

        Account tenantAAccount = accountRepository.save(
                new Account(Tenant.TENANT_A, "ACC-A-001", "Customer A", "KES")
        );

        Account tenantBAccount = accountRepository.save(
                new Account(Tenant.TENANT_B, "ACC-B-001", "Customer B", "KES")
        );

        PaymentInvestigation tenantAEligible = investigationRepository.save(
                new PaymentInvestigation(Tenant.TENANT_A, tenantAAccount, "PAY-REVERSED-001", PaymentOutcome.REVERSED, true)
        );

        PaymentInvestigation tenantAIneligible = investigationRepository.save(
                new PaymentInvestigation(Tenant.TENANT_A, tenantAAccount, "PAY-PENDING-001", PaymentOutcome.PENDING, false)
        );

        PaymentInvestigation tenantBEligible = investigationRepository.save(
                new PaymentInvestigation(Tenant.TENANT_B, tenantBAccount, "PAY-REVERSED-002", PaymentOutcome.REVERSED, true)
        );

        tenantAEligibleInvestigationId = tenantAEligible.getId();
        tenantAIneligibleInvestigationId = tenantAIneligible.getId();
        tenantBEligibleInvestigationId = tenantBEligible.getId();
    }

    private int supportCaseCount() {
        return JdbcTestUtils.countRowsInTable(jdbcTemplate, "support_cases");
    }

    @Test
    void shouldCreateSupportCaseForEligibleInvestigation() throws Exception {
        String request = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "idem-create-001",
                    "description": "Customer reports payment not reflected"
                }
                """.formatted(tenantAEligibleInvestigationId);

        mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.caseType").value("REVIEW"))
                .andExpect(jsonPath("$.accountNumber").value("ACC-A-001"))
                .andExpect(jsonPath("$.paymentReference").value("PAY-REVERSED-001"))
                .andExpect(jsonPath("$.paymentOutcome").value("REVERSED"));

        assertThat(supportCaseCount()).isEqualTo(1);
    }

    @Test
    void shouldRejectSupportCaseForIneligibleInvestigation() throws Exception {
        String request = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "idem-ineligible-001",
                    "description": "Customer reports pending payment"
                }
                """.formatted(tenantAIneligibleInvestigationId);

        mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict());

        assertThat(supportCaseCount()).isZero();
    }

    @Test
    void shouldRejectSecondSupportCaseForSameInvestigation() throws Exception {
        String firstRequest = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "idem-first-001",
                    "description": "First investigation review"
                }
                """.formatted(tenantAEligibleInvestigationId);

        String secondRequest = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "idem-second-001",
                    "description": "Another investigation review"
                }
                """.formatted(tenantAEligibleInvestigationId);

        mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstRequest))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondRequest))
                .andExpect(status().isConflict());

        assertThat(supportCaseCount()).isEqualTo(1);
    }

    @Test
    void shouldReturnExistingCaseWhenSameIdempotencyKeyAndPayloadAreUsed() throws Exception {
        String request = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "idem-retry-001",
                    "description": "Customer reports payment not reflected"
                }
                """.formatted(tenantAEligibleInvestigationId);

        String firstResponse = mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String secondResponse = mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(secondResponse).isEqualTo(firstResponse);
        assertThat(supportCaseCount()).isEqualTo(1);
    }

    @Test
    void shouldRejectSameIdempotencyKeyWithDifferentPayload() throws Exception {
        String firstRequest = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "idem-conflict-001",
                    "description": "Customer reports payment not reflected"
                }
                """.formatted(tenantAEligibleInvestigationId);

        String secondRequest = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "idem-conflict-001",
                    "description": "Customer claims they were charged twice"
                }
                """.formatted(tenantAEligibleInvestigationId);

        mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstRequest))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondRequest))
                .andExpect(status().isConflict());

        assertThat(supportCaseCount()).isEqualTo(1);
    }

    @Test
    void shouldAllowTenantToRetrieveItsOwnSupportCase() throws Exception {
        String request = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "tenant-a-case-001",
                    "description": "Tenant A payment investigation"
                }
                """.formatted(tenantAEligibleInvestigationId);

        String response = mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        UUID caseId = UUID.fromString(JsonPath.read(response, "$.id"));

        mockMvc.perform(get("/api/support-cases/" + caseId)
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caseId.toString()));
    }

    @Test
    void shouldNotAllowTenantToRetrieveAnotherTenantsSupportCase() throws Exception {
        String request = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "tenant-a-private-case-001",
                    "description": "Private Tenant A case"
                }
                """.formatted(tenantAEligibleInvestigationId);

        String response = mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        UUID caseId = UUID.fromString(JsonPath.read(response, "$.id"));

        mockMvc.perform(get("/api/support-cases/" + caseId)
                        .header("Authorization", "Bearer tenant-b-demo-token"))
                .andExpect(status().isNotFound());

        assertThat(supportCaseCount()).isEqualTo(1);
    }

    @Test
    void shouldReturnPaginatedSupportCases() throws Exception {
        createCase(tenantAEligibleInvestigationId, "pagination-case-001", "First payment investigation");

        PaymentInvestigation secondInvestigation = investigationRepository.save(
                new PaymentInvestigation(
                        Tenant.TENANT_A,
                        accountRepository.findByTenantAndAccountNumber(Tenant.TENANT_A, "ACC-A-001").orElseThrow(),
                        "PAY-REVERSED-PAGINATION",
                        PaymentOutcome.REVERSED,
                        true
                )
        );

        createCase(secondInvestigation.getId(), "pagination-case-002", "Second payment investigation");

        mockMvc.perform(get("/api/support-cases")
                        .param("page", "0")
                        .param("size", "1")
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.size").value(1))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2))
                .andExpect(jsonPath("$.pageable").doesNotExist());
    }

    private UUID createCase(UUID investigationId, String idempotencyKey, String description) throws Exception {
        String request = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "%s",
                    "description": "%s"
                }
                """.formatted(investigationId, idempotencyKey, description);

        MvcResult result = mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andReturn();

        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    @Test
    void shouldCreateOnlyOneCaseForConcurrentIdenticalRequests() throws Exception {
        String request = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "concurrent-case-001",
                    "description": "Concurrent payment investigation"
                }
                """.formatted(tenantAEligibleInvestigationId);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            CompletableFuture<MvcResult> firstRequest = CompletableFuture.supplyAsync(() -> performCreateRequest(request), executor);
            CompletableFuture<MvcResult> secondRequest = CompletableFuture.supplyAsync(() -> performCreateRequest(request), executor);

            MvcResult firstResult = firstRequest.get(15, TimeUnit.SECONDS);
            MvcResult secondResult = secondRequest.get(15, TimeUnit.SECONDS);

            int firstStatus = firstResult.getResponse().getStatus();
            int secondStatus = secondResult.getResponse().getStatus();

            assertThat(firstStatus).isIn(200, 201);
            assertThat(secondStatus).isIn(200, 201);

            UUID firstCaseId = UUID.fromString(JsonPath.read(firstResult.getResponse().getContentAsString(), "$.id"));
            UUID secondCaseId = UUID.fromString(JsonPath.read(secondResult.getResponse().getContentAsString(), "$.id"));

            assertThat(firstCaseId).isEqualTo(secondCaseId);
            assertThat(supportCaseCount()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    private MvcResult performCreateRequest(String request) {
        try {
            return mockMvc.perform(post("/api/support-cases")
                            .header("Authorization", "Bearer tenant-a-demo-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(request))
                    .andReturn();
        } catch (Exception exception) {
            throw new RuntimeException(exception);
        }
    }

    @Test
    void shouldPersistSupportCaseWhenNotificationFails() throws Exception {
        doThrow(new RuntimeException("SMTP server unavailable"))
                .when(notificationService)
                .sendCaseCreatedNotification(any(CaseCreatedEvent.class));

        String request = """
            {
                "investigationId": "%s",
                "idempotencyKey": "notification-failure-001",
                "description": "Customer reports missing payment"
            }
            """.formatted(tenantAEligibleInvestigationId);

        mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        verify(notificationService).sendCaseCreatedNotification(any(CaseCreatedEvent.class));
        assertThat(supportCaseCount()).isEqualTo(1);
    }

    @Test
    void shouldNotAllowTenantToCreateCaseFromAnotherTenantsInvestigation() throws Exception {
        String request = """
            {"investigationId": "%s", "idempotencyKey": "cross-tenant-001", "description": "Attempt"}
            """.formatted(tenantAEligibleInvestigationId);

        mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-b-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isNotFound());

        assertThat(supportCaseCount()).isZero();
    }

    @Test
    void shouldOnlyListSupportCasesOfAuthenticatedTenant() throws Exception {
        createCase(tenantAEligibleInvestigationId, "list-a-001", "Tenant A case");

        String requestB = """
            {"investigationId": "%s", "idempotencyKey": "list-b-001", "description": "Tenant B case"}
            """.formatted(tenantBEligibleInvestigationId);
        mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-b-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestB))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].description").value("Tenant A case"));
    }
}