
package com.dlight.atlasassist.supportcase;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.common.events.CaseCreatedEvent;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.investigation.repository.PaymentInvestigationRepository;
import com.dlight.atlasassist.notification.NotificationService;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseRequest;
import com.dlight.atlasassist.supportcase.repository.SupportCaseRepository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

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

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class SupportCaseIntegrationTests {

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

    @MockitoBean
    private NotificationService notificationService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PaymentInvestigationRepository investigationRepository;

    @Autowired
    private SupportCaseRepository supportCaseRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID tenantAEligibleInvestigationId;
    private UUID tenantAIneligibleInvestigationId;
    private UUID tenantBEligibleInvestigationId;

    @BeforeEach
    void setUp() {

        supportCaseRepository.deleteAll();
        investigationRepository.deleteAll();
        accountRepository.deleteAll();

        Account tenantAAccount = accountRepository.save(
                new Account(
                        Tenant.TENANT_A,
                        "ACC-A-001",
                        "Customer A",
                        "KES"
                )
        );

        Account tenantBAccount = accountRepository.save(
                new Account(
                        Tenant.TENANT_B,
                        "ACC-B-001",
                        "Customer B",
                        "KES"
                )
        );

        PaymentInvestigation tenantAEligible = investigationRepository.save(
                new PaymentInvestigation(
                        Tenant.TENANT_A,
                        tenantAAccount,
                        "PAY-REVERSED-001",
                        PaymentOutcome.REVERSED,
                        true
                )
        );

        PaymentInvestigation tenantAIneligible = investigationRepository.save(
                new PaymentInvestigation(
                        Tenant.TENANT_A,
                        tenantAAccount,
                        "PAY-PENDING-001",
                        PaymentOutcome.PENDING,
                        false
                )
        );

        PaymentInvestigation tenantBEligible = investigationRepository.save(
                new PaymentInvestigation(
                        Tenant.TENANT_B,
                        tenantBAccount,
                        "PAY-REVERSED-002",
                        PaymentOutcome.REVERSED,
                        true
                )
        );

        tenantAEligibleInvestigationId = tenantAEligible.getId();
        tenantAIneligibleInvestigationId = tenantAIneligible.getId();
        tenantBEligibleInvestigationId = tenantBEligible.getId();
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
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.investigationId")
                        .value(tenantAEligibleInvestigationId.toString()))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.description")
                        .value("Customer reports payment not reflected"));

        assertThat(supportCaseRepository.count()).isEqualTo(1);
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

        assertThat(supportCaseRepository.count()).isZero();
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

        assertThat(supportCaseRepository.count()).isEqualTo(1);
    }

    @Test
    void shouldReturnExistingCaseWhenSameIdempotencyKeyAndPayloadAreUsed()
            throws Exception {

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
                .andReturn()
                .getResponse()
                .getContentAsString();

        String secondResponse = mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(secondResponse).isEqualTo(firstResponse);
        assertThat(supportCaseRepository.count()).isEqualTo(1);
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

        assertThat(supportCaseRepository.count()).isEqualTo(1);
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
                .andReturn()
                .getResponse()
                .getContentAsString();

        UUID caseId = UUID.fromString(
                JsonPath.read(response, "$.id")
        );

        mockMvc.perform(get("/api/support-cases/" + caseId)
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caseId.toString()))
                .andExpect(jsonPath("$.description")
                        .value("Tenant A payment investigation"));
    }

    @Test
    void shouldNotAllowTenantToRetrieveAnotherTenantsSupportCase()
            throws Exception {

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
                .andReturn()
                .getResponse()
                .getContentAsString();

        UUID caseId = UUID.fromString(
                JsonPath.read(response, "$.id")
        );

        mockMvc.perform(get("/api/support-cases/" + caseId)
                        .header("Authorization", "Bearer tenant-b-demo-token"))
                .andExpect(status().isNotFound());

        assertThat(supportCaseRepository.count()).isEqualTo(1);
    }

    @Test
    void shouldReturnSupportCaseById() throws Exception {

        String request = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "retrieve-case-001",
                    "description": "Payment investigation retrieval test"
                }
                """.formatted(tenantAEligibleInvestigationId);

        String response = mockMvc.perform(post("/api/support-cases")
                        .header("Authorization", "Bearer tenant-a-demo-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        UUID caseId = UUID.fromString(
                JsonPath.read(response, "$.id")
        );

        mockMvc.perform(get("/api/support-cases/{id}", caseId)
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(caseId.toString()))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void shouldReturn404WhenSupportCaseDoesNotExist() throws Exception {

        UUID unknownId = UUID.randomUUID();

        mockMvc.perform(get("/api/support-cases/{id}", unknownId)
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnPaginatedSupportCases() throws Exception {

        createCase(
                tenantAEligibleInvestigationId,
                "pagination-case-001",
                "First payment investigation"
        );

        // Create another eligible investigation for the second case.
        PaymentInvestigation secondInvestigation =
                investigationRepository.save(
                        new PaymentInvestigation(
                                Tenant.TENANT_A,
                                accountRepository.findByTenantAndAccountNumber(
                                        Tenant.TENANT_A,
                                        "ACC-A-001"
                                ).orElseThrow(),
                                "PAY-REVERSED-PAGINATION",
                                PaymentOutcome.REVERSED,
                                true
                        )
                );

        createCase(
                secondInvestigation.getId(),
                "pagination-case-002",
                "Second payment investigation"
        );

        mockMvc.perform(get("/api/support-cases")
                        .param("page", "0")
                        .param("size", "1")
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.size").value(1));
    }

    @Test
    void shouldOnlyReturnSupportCasesBelongingToAuthenticatedTenant()
            throws Exception {

        // Create a case belonging to Tenant A.
        createCase(
                tenantAEligibleInvestigationId,
                "tenant-a-pagination-001",
                "Tenant A support case",
                "tenant-a-demo-token"
        );

        // Create a case belonging to Tenant B.
        createCase(
                tenantBEligibleInvestigationId,
                "tenant-b-pagination-001",
                "Tenant B support case",
                "tenant-b-demo-token"
        );

        // Tenant A should only see its own case.
        mockMvc.perform(get("/api/support-cases")
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer tenant-a-demo-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].description")
                        .value("Tenant A support case"));
    }

    /**
     * Convenience helper for tests that create Tenant A support cases.
     * Existing three-argument calls can continue using this method.
     */
    private UUID createCase(
            UUID investigationId,
            String idempotencyKey,
            String description
    ) throws Exception {

        return createCase(
                investigationId,
                idempotencyKey,
                description,
                "tenant-a-demo-token"
        );
    }

    /**
     * Creates a support case using the explicitly supplied tenant token.
     * Use this for cross-tenant tests.
     */
    private UUID createCase(
            UUID investigationId,
            String idempotencyKey,
            String description,
            String token
    ) throws Exception {

        String request = objectMapper.writeValueAsString(
                new CreateSupportCaseRequest(
                        investigationId,
                        idempotencyKey,
                        description
                )
        );

        MvcResult result = mockMvc.perform(
                        post("/api/support-cases")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request)
                )
                .andExpect(status().isCreated())
                .andReturn();

        return UUID.fromString(
                JsonPath.read(
                        result.getResponse().getContentAsString(),
                        "$.id"
                )
        );
    }

    @Test
    void shouldCreateOnlyOneCaseForConcurrentIdenticalRequests()
            throws Exception {

        String request = """
                {
                    "investigationId": "%s",
                    "idempotencyKey": "concurrent-case-001",
                    "description": "Concurrent payment investigation"
                }
                """.formatted(tenantAEligibleInvestigationId);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {

            CompletableFuture<MvcResult> firstRequest =
                    CompletableFuture.supplyAsync(
                            () -> performCreateRequest(request),
                            executor
                    );

            CompletableFuture<MvcResult> secondRequest =
                    CompletableFuture.supplyAsync(
                            () -> performCreateRequest(request),
                            executor
                    );

            MvcResult firstResult = firstRequest.get(15, TimeUnit.SECONDS);
            MvcResult secondResult = secondRequest.get(15, TimeUnit.SECONDS);

            int firstStatus = firstResult.getResponse().getStatus();
            int secondStatus = secondResult.getResponse().getStatus();

            assertThat(firstStatus).isIn(200, 201);
            assertThat(secondStatus).isIn(200, 201);

            UUID firstCaseId = UUID.fromString(
                    JsonPath.read(
                            firstResult.getResponse().getContentAsString(),
                            "$.id"
                    )
            );

            UUID secondCaseId = UUID.fromString(
                    JsonPath.read(
                            secondResult.getResponse().getContentAsString(),
                            "$.id"
                    )
            );

            assertThat(firstCaseId).isEqualTo(secondCaseId);
            assertThat(supportCaseRepository.count()).isEqualTo(1);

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
    void shouldSendNotificationAfterCaseCreation() throws Exception {

        String request = """
            {
                "investigationId": "%s",
                "idempotencyKey": "notification-success-001",
                "description": "Customer reports payment not reflected"
            }
            """.formatted(tenantAEligibleInvestigationId);

        mockMvc.perform(post("/api/support-cases")
                        .header(
                                "Authorization",
                                "Bearer tenant-a-demo-token"
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        verify(notificationService)
                .sendCaseCreatedNotification(any(CaseCreatedEvent.class));

        assertThat(supportCaseRepository.count()).isEqualTo(1);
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
                        .header(
                                "Authorization",
                                "Bearer tenant-a-demo-token"
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        verify(notificationService)
                .sendCaseCreatedNotification(any(CaseCreatedEvent.class));

        assertThat(supportCaseRepository.count()).isEqualTo(1);
    }

    @Test
    void shouldNotSendDuplicateNotificationForIdempotentRetry() throws Exception {

        String request = """
            {
                "investigationId": "%s",
                "idempotencyKey": "notification-idempotency-001",
                "description": "Customer reports payment not reflected"
            }
            """.formatted(tenantAEligibleInvestigationId);

        // First request creates the case.
        mockMvc.perform(post("/api/support-cases")
                        .header(
                                "Authorization",
                                "Bearer tenant-a-demo-token"
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        // Retry returns the existing case.
        mockMvc.perform(post("/api/support-cases")
                        .header(
                                "Authorization",
                                "Bearer tenant-a-demo-token"
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk());

        // Only one notification should have been sent.
        verify(notificationService)
                .sendCaseCreatedNotification(any(CaseCreatedEvent.class));

        verifyNoMoreInteractions(notificationService);

        assertThat(supportCaseRepository.count()).isEqualTo(1);
    }
}
