package com.dlight.atlasassist.supportcase;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.common.events.CaseCreatedEvent;
import com.dlight.atlasassist.exception.ConflictException;
import com.dlight.atlasassist.exception.ResourceNotFoundException;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.investigation.enums.CaseType;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.investigation.repository.PaymentInvestigationRepository;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseRequest;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseResult;
import com.dlight.atlasassist.supportcase.dto.SupportCaseResponse;
import com.dlight.atlasassist.supportcase.dto.SupportCaseSummaryResponse;
import com.dlight.atlasassist.supportcase.entity.SupportCase;
import com.dlight.atlasassist.supportcase.enums.SupportCaseStatus;
import com.dlight.atlasassist.supportcase.repository.SupportCaseRepository;
import com.dlight.atlasassist.supportcase.service.SupportCaseServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for support-case creation rules: eligibility, one case per
 * investigation, idempotent retries and payload-conflict detection.
 */
@ExtendWith(MockitoExtension.class)
class SupportCaseServiceImplTest {

    private static final Tenant TENANT = Tenant.TENANT_A;
    private static final UUID INVESTIGATION_ID = UUID.randomUUID();
    private static final String KEY = "idem-001";
    private static final String DESCRIPTION = "Reversed payment review";

    @Mock
    private SupportCaseRepository supportCaseRepository;

    @Mock
    private PaymentInvestigationRepository investigationRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SupportCaseServiceImpl service;

    private Account account;
    private PaymentInvestigation eligibleInvestigation;

    @BeforeEach
    void setUp() {
        service = new SupportCaseServiceImpl(
                supportCaseRepository,
                investigationRepository,
                eventPublisher
        );
        account = new Account(TENANT, "ACC-001", "Demo Customer", "KES");
        eligibleInvestigation = investigation(PaymentOutcome.REVERSED, true);
    }

    // ---------------------------------------------------------------
    // Creation
    // ---------------------------------------------------------------

    @Test
    void createsCaseForEligibleInvestigation() {
        givenInvestigationLocked(eligibleInvestigation);
        givenSaveAssignsId();

        CreateSupportCaseResult result = service.create(request(KEY, DESCRIPTION), TENANT);

        assertThat(result.created()).isTrue();
        SupportCaseResponse body = result.supportCase();
        assertThat(body.id()).isNotNull();
        assertThat(body.investigationId()).isEqualTo(INVESTIGATION_ID);
        assertThat(body.idempotencyKey()).isEqualTo(KEY);
        assertThat(body.description()).isEqualTo(DESCRIPTION);
        assertThat(body.status()).isEqualTo(SupportCaseStatus.OPEN);
        assertThat(body.caseType()).isEqualTo(CaseType.REVIEW);
        assertThat(body.accountNumber()).isEqualTo("ACC-001");
        assertThat(body.paymentReference()).isEqualTo("PAY-REF-001");
        assertThat(body.paymentOutcome()).isEqualTo(PaymentOutcome.REVERSED);

        SupportCase saved = capturedSavedCase();
        assertThat(saved.getTenant()).isEqualTo(TENANT);
        assertThat(saved.getCaseType()).isEqualTo(CaseType.REVIEW);
        assertThat(saved.getPayloadHash()).matches("[0-9a-f]{64}");
    }

    @Test
    void notFoundPaymentCreatesMissingPaymentCase() {
        givenInvestigationLocked(investigation(PaymentOutcome.NOT_FOUND, true));
        givenSaveAssignsId();

        CreateSupportCaseResult result = service.create(request(KEY, DESCRIPTION), TENANT);

        assertThat(result.supportCase().caseType()).isEqualTo(CaseType.MISSING_PAYMENT);
        assertThat(result.supportCase().paymentOutcome()).isEqualTo(PaymentOutcome.NOT_FOUND);
    }

    @Test
    void appliedPaymentWithoutTokenCreatesReviewCase() {
        givenInvestigationLocked(investigation(PaymentOutcome.APPLIED, true));
        givenSaveAssignsId();

        CreateSupportCaseResult result = service.create(request(KEY, DESCRIPTION), TENANT);

        assertThat(result.supportCase().caseType()).isEqualTo(CaseType.REVIEW);
    }

    @Test
    void publishesCaseCreatedEventWithCaseDetails() {
        givenInvestigationLocked(eligibleInvestigation);
        givenSaveAssignsId();

        CreateSupportCaseResult result = service.create(request(KEY, DESCRIPTION), TENANT);

        ArgumentCaptor<CaseCreatedEvent> event = ArgumentCaptor.forClass(CaseCreatedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue().caseId()).isEqualTo(result.supportCase().id());
        assertThat(event.getValue().tenant()).isEqualTo(TENANT);
        assertThat(event.getValue().accountNumber()).isEqualTo("ACC-001");
        assertThat(event.getValue().paymentReference()).isEqualTo("PAY-REF-001");
    }

    @Test
    void rejectsIneligibleInvestigation() {
        givenInvestigationLocked(investigation(PaymentOutcome.PENDING, false));

        assertThatThrownBy(() -> service.create(request(KEY, DESCRIPTION), TENANT))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not eligible");

        assertNothingSavedOrPublished();
    }

    @Test
    void rejectsSecondCaseForSameInvestigationWithDifferentKey() {
        givenInvestigationLocked(eligibleInvestigation);
        when(supportCaseRepository.existsByTenantAndInvestigation_Id(TENANT, INVESTIGATION_ID))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(request("another-key", DESCRIPTION), TENANT))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");

        assertNothingSavedOrPublished();
    }

    @Test
    void investigationOfAnotherTenantIsNotFound() {
        // The lookup is scoped by tenant; another tenant's investigation is absent.
        assertThatThrownBy(() -> service.create(request(KEY, DESCRIPTION), Tenant.TENANT_B))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(investigationRepository).findByIdAndTenantForUpdate(INVESTIGATION_ID, Tenant.TENANT_B);
        assertNothingSavedOrPublished();
    }

    // ---------------------------------------------------------------
    // Idempotency
    // ---------------------------------------------------------------

    @Test
    void retryWithSameKeyAndPayloadReturnsExistingCase() {
        SupportCase existing = existingCaseFor(request(KEY, DESCRIPTION));
        when(supportCaseRepository.findByTenantAndIdempotencyKey(TENANT, KEY))
                .thenReturn(Optional.of(existing));

        CreateSupportCaseResult result = service.create(request(KEY, DESCRIPTION), TENANT);

        assertThat(result.created()).isFalse();
        assertThat(result.supportCase().id()).isEqualTo(existing.getId());
        // Short-circuits before locking the investigation.
        verify(investigationRepository, never()).findByIdAndTenantForUpdate(any(), any());
        assertNothingSavedOrPublished();
    }

    @Test
    void sameKeyWithDifferentDescriptionIsConflict() {
        SupportCase existing = existingCaseFor(request(KEY, DESCRIPTION));
        when(supportCaseRepository.findByTenantAndIdempotencyKey(TENANT, KEY))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.create(request(KEY, "Charged twice"), TENANT))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("different payload");

        assertNothingSavedOrPublished();
    }

    @Test
    void sameKeyWithDifferentInvestigationIsConflict() {
        SupportCase existing = existingCaseFor(request(KEY, DESCRIPTION));
        when(supportCaseRepository.findByTenantAndIdempotencyKey(TENANT, KEY))
                .thenReturn(Optional.of(existing));

        CreateSupportCaseRequest otherInvestigation =
                new CreateSupportCaseRequest(UUID.randomUUID(), KEY, DESCRIPTION);

        assertThatThrownBy(() -> service.create(otherInvestigation, TENANT))
                .isInstanceOf(ConflictException.class);

        assertNothingSavedOrPublished();
    }

    @Test
    void caseCreatedByConcurrentRequestIsFoundAfterLockAndReturned() {
        // Simulates the race: the first lookup misses, a concurrent request commits
        // while this one waits for the investigation lock, and the second lookup hits.
        SupportCase existing = existingCaseFor(request(KEY, DESCRIPTION));
        when(supportCaseRepository.findByTenantAndIdempotencyKey(TENANT, KEY))
                .thenReturn(Optional.empty(), Optional.of(existing));

        CreateSupportCaseResult result = service.create(request(KEY, DESCRIPTION), TENANT);

        assertThat(result.created()).isFalse();
        assertThat(result.supportCase().id()).isEqualTo(existing.getId());
        verify(investigationRepository).findByIdAndTenantForUpdate(INVESTIGATION_ID, TENANT);
        assertNothingSavedOrPublished();
    }

    // ---------------------------------------------------------------
    // Retrieval
    // ---------------------------------------------------------------

    @Test
    void getByIdReturnsCaseOfSameTenant() {
        SupportCase supportCase = persistedCase();
        when(supportCaseRepository.findByIdAndTenant(supportCase.getId(), TENANT))
                .thenReturn(Optional.of(supportCase));

        SupportCaseResponse response = service.getById(supportCase.getId(), TENANT);

        assertThat(response.id()).isEqualTo(supportCase.getId());
        assertThat(response.investigationId()).isEqualTo(INVESTIGATION_ID);
    }

    @Test
    void getByIdOfAnotherTenantsCaseIsNotFound() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> service.getById(id, Tenant.TENANT_B))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(supportCaseRepository).findByIdAndTenant(id, Tenant.TENANT_B);
    }

    @Test
    void getAllMapsTenantScopedPage() {
        SupportCase supportCase = persistedCase();
        Pageable pageable = PageRequest.of(0, 10);
        when(supportCaseRepository.findAllByTenant(TENANT, pageable))
                .thenReturn(new PageImpl<>(List.of(supportCase), pageable, 1));

        Page<SupportCaseSummaryResponse> page = service.getAll(TENANT, pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).singleElement().satisfies(summary -> {
            assertThat(summary.id()).isEqualTo(supportCase.getId());
            assertThat(summary.investigationId()).isEqualTo(INVESTIGATION_ID);
            assertThat(summary.status()).isEqualTo(SupportCaseStatus.OPEN);
        });
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    private CreateSupportCaseRequest request(String key, String description) {
        return new CreateSupportCaseRequest(INVESTIGATION_ID, key, description);
    }

    private PaymentInvestigation investigation(PaymentOutcome outcome, boolean eligible) {
        PaymentInvestigation investigation =
                new PaymentInvestigation(TENANT, account, "PAY-REF-001", outcome, eligible);
        ReflectionTestUtils.setField(investigation, "id", INVESTIGATION_ID);
        return investigation;
    }

    private SupportCase persistedCase() {
        SupportCase supportCase =
                new SupportCase(TENANT, eligibleInvestigation, KEY, "hash", DESCRIPTION);
        ReflectionTestUtils.setField(supportCase, "id", UUID.randomUUID());
        return supportCase;
    }

    private void givenInvestigationLocked(PaymentInvestigation investigation) {
        when(investigationRepository.findByIdAndTenantForUpdate(INVESTIGATION_ID, TENANT))
                .thenReturn(Optional.of(investigation));
    }

    /** Stands in for the database assigning the primary key on insert. */
    private void givenSaveAssignsId() {
        when(supportCaseRepository.saveAndFlush(any(SupportCase.class)))
                .thenAnswer(invocation -> {
                    SupportCase supportCase = invocation.getArgument(0);
                    ReflectionTestUtils.setField(supportCase, "id", UUID.randomUUID());
                    return supportCase;
                });
    }

    private SupportCase capturedSavedCase() {
        ArgumentCaptor<SupportCase> captor = ArgumentCaptor.forClass(SupportCase.class);
        verify(supportCaseRepository).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    /**
     * Creates a case through the service so it carries the real payload hash,
     * then clears recorded calls so the test only verifies its own interactions.
     */
    private SupportCase existingCaseFor(CreateSupportCaseRequest request) {
        givenInvestigationLocked(eligibleInvestigation);
        givenSaveAssignsId();
        service.create(request, TENANT);
        SupportCase existing = capturedSavedCase();
        clearInvocations(supportCaseRepository, investigationRepository, eventPublisher);
        return existing;
    }

    private void assertNothingSavedOrPublished() {
        verify(supportCaseRepository, never()).saveAndFlush(any());
        verify(eventPublisher, never()).publishEvent(any());
    }
}
