package com.dlight.atlasassist.investigation;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.exception.PaymentProviderUnavailableException;
import com.dlight.atlasassist.exception.ResourceNotFoundException;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationRequest;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationResponse;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.investigation.service.PaymentInvestigationPersistenceService;
import com.dlight.atlasassist.investigation.service.PaymentInvestigationServiceImpl;
import com.dlight.atlasassist.paymentprovider.PaymentProviderClient;
import com.dlight.atlasassist.paymentprovider.PaymentProviderResult;
import com.dlight.atlasassist.supportcase.policy.SupportCaseEligibilityPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the investigation rules, with the provider and persistence mocked.
 * Uses the real {@link SupportCaseEligibilityPolicy} so each test checks the
 * outcome-to-eligibility rule end to end.
 */
@ExtendWith(MockitoExtension.class)
class PaymentInvestigationServiceImplTest {

    private static final Tenant TENANT = Tenant.TENANT_A;
    private static final String ACCOUNT_NUMBER = "ACC-001";
    private static final String REFERENCE = "PAY-REF-001";

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private PaymentProviderClient paymentProviderClient;

    @Mock
    private PaymentInvestigationPersistenceService persistenceService;

    private PaymentInvestigationServiceImpl service;

    private final Account account =
            new Account(TENANT, ACCOUNT_NUMBER, "Demo Customer", "KES");

    @BeforeEach
    void setUp() {
        service = new PaymentInvestigationServiceImpl(
                accountRepository,
                paymentProviderClient,
                new SupportCaseEligibilityPolicy(),
                persistenceService
        );
    }

    // ---------------------------------------------------------------
    // Outcome rules
    // ---------------------------------------------------------------

    @Test
    void appliedWithToken_returnsTokenAndIsNotEligible() {
        givenAccountExists();
        givenProviderReturns(PaymentOutcome.APPLIED, "MOCK-TOKEN-001");
        givenPersistenceSavesInvestigation();

        PaymentInvestigationResponse response = investigate(ACCOUNT_NUMBER, REFERENCE);

        assertThat(response.outcome()).isEqualTo(PaymentOutcome.APPLIED);
        assertThat(response.paymentToken()).isEqualTo("MOCK-TOKEN-001");
        assertThat(response.supportCaseEligible()).isFalse();
        assertThat(response.recommendation()).contains("Share the payment token");
        // The account loaded for the tenant check is reused, not looked up again.
        verify(persistenceService).save(TENANT, account, REFERENCE, PaymentOutcome.APPLIED, false);
    }

    @Test
    void appliedWithoutToken_returnsNoTokenAndIsEligibleForReview() {
        givenAccountExists();
        givenProviderReturns(PaymentOutcome.APPLIED, null);
        givenPersistenceSavesInvestigation();

        PaymentInvestigationResponse response = investigate(ACCOUNT_NUMBER, REFERENCE);

        assertThat(response.paymentToken()).isNull();
        assertThat(response.supportCaseEligible()).isTrue();
        assertThat(response.recommendation()).contains("no token is available");
    }

    @Test
    void appliedWithBlankToken_isTreatedAsMissingToken() {
        givenAccountExists();
        givenProviderReturns(PaymentOutcome.APPLIED, "   ");
        givenPersistenceSavesInvestigation();

        PaymentInvestigationResponse response = investigate(ACCOUNT_NUMBER, REFERENCE);

        assertThat(response.paymentToken()).isNull();
        assertThat(response.supportCaseEligible()).isTrue();
    }

    @Test
    void pending_advisesWaitingAndIsNotEligible() {
        givenAccountExists();
        givenProviderReturns(PaymentOutcome.PENDING, null);
        givenPersistenceSavesInvestigation();

        PaymentInvestigationResponse response = investigate(ACCOUNT_NUMBER, REFERENCE);

        assertThat(response.outcome()).isEqualTo(PaymentOutcome.PENDING);
        assertThat(response.supportCaseEligible()).isFalse();
        assertThat(response.recommendation()).contains("wait");
    }

    @Test
    void reversed_isEligibleAndNeverExposesToken_evenIfProviderSendsOne() {
        givenAccountExists();
        givenProviderReturns(PaymentOutcome.REVERSED, "STALE-TOKEN");
        givenPersistenceSavesInvestigation();

        PaymentInvestigationResponse response = investigate(ACCOUNT_NUMBER, REFERENCE);

        assertThat(response.outcome()).isEqualTo(PaymentOutcome.REVERSED);
        assertThat(response.paymentToken()).isNull();
        assertThat(response.supportCaseEligible()).isTrue();
    }

    @Test
    void notFound_isEligibleForMissingPaymentCase() {
        givenAccountExists();
        givenProviderReturns(PaymentOutcome.NOT_FOUND, null);
        givenPersistenceSavesInvestigation();

        PaymentInvestigationResponse response = investigate(ACCOUNT_NUMBER, REFERENCE);

        assertThat(response.outcome()).isEqualTo(PaymentOutcome.NOT_FOUND);
        assertThat(response.supportCaseEligible()).isTrue();
        assertThat(response.recommendation()).contains("not found");
    }

    // ---------------------------------------------------------------
    // Provider failures: never report a payment as missing
    // ---------------------------------------------------------------

    @Test
    void providerUnavailable_isReportedAsUnavailableNotMissing() {
        givenAccountExists();
        when(paymentProviderClient.investigate(ACCOUNT_NUMBER, REFERENCE))
                .thenThrow(new PaymentProviderUnavailableException("outage"));
        givenPersistenceSavesInvestigation();

        PaymentInvestigationResponse response = investigate(ACCOUNT_NUMBER, REFERENCE);

        assertThat(response.outcome())
                .isEqualTo(PaymentOutcome.PROVIDER_UNAVAILABLE)
                .isNotEqualTo(PaymentOutcome.NOT_FOUND);
        assertThat(response.paymentToken()).isNull();
        assertThat(response.supportCaseEligible()).isFalse();
        assertThat(response.recommendation()).contains("Retry");
        verify(persistenceService).save(
                TENANT, account, REFERENCE, PaymentOutcome.PROVIDER_UNAVAILABLE, false);
    }

    @Test
    void unexpectedProviderError_propagatesAndIsNotTurnedIntoAResult() {
        givenAccountExists();
        when(paymentProviderClient.investigate(ACCOUNT_NUMBER, REFERENCE))
                .thenThrow(new IllegalStateException("bug in provider client"));

        assertThatThrownBy(() -> investigate(ACCOUNT_NUMBER, REFERENCE))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(persistenceService);
    }

    @Test
    void nullProviderResult_isRejectedAndNothingIsSaved() {
        givenAccountExists();
        when(paymentProviderClient.investigate(ACCOUNT_NUMBER, REFERENCE)).thenReturn(null);

        assertThatThrownBy(() -> investigate(ACCOUNT_NUMBER, REFERENCE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("invalid response");

        verifyNoInteractions(persistenceService);
    }

    // ---------------------------------------------------------------
    // Tenant scoping and input normalisation
    // ---------------------------------------------------------------

    @Test
    void accountOfAnotherTenant_isNotFoundAndProviderIsNeverCalled() {
        // The repository is queried with the caller's tenant; another tenant's
        // account is simply absent (the mock returns Optional.empty() by default).
        assertThatThrownBy(() -> service.investigate(
                new PaymentInvestigationRequest(ACCOUNT_NUMBER, REFERENCE),
                Tenant.TENANT_B))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(accountRepository).findByTenantAndAccountNumber(Tenant.TENANT_B, ACCOUNT_NUMBER);
        verifyNoInteractions(paymentProviderClient, persistenceService);
    }

    @Test
    void inputIsTrimmedAndAccountNumberUpperCased() {
        givenAccountExists();
        givenProviderReturns(PaymentOutcome.PENDING, null);
        givenPersistenceSavesInvestigation();

        PaymentInvestigationResponse response =
                investigate("  acc-001  ", "  " + REFERENCE + "  ");

        assertThat(response.accountNumber()).isEqualTo(ACCOUNT_NUMBER);
        assertThat(response.paymentReference()).isEqualTo(REFERENCE);
        verify(accountRepository).findByTenantAndAccountNumber(TENANT, ACCOUNT_NUMBER);
        verify(paymentProviderClient).investigate(ACCOUNT_NUMBER, REFERENCE);
    }

    @Test
    void persistenceIsSkippedWhenAccountIsMissing() {
        assertThatThrownBy(() -> investigate("UNKNOWN-001", REFERENCE))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(persistenceService, never())
                .save(any(), any(), anyString(), any(), anyBoolean());
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    private PaymentInvestigationResponse investigate(String accountNumber, String reference) {
        return service.investigate(
                new PaymentInvestigationRequest(accountNumber, reference),
                TENANT
        );
    }

    private void givenAccountExists() {
        when(accountRepository.findByTenantAndAccountNumber(TENANT, ACCOUNT_NUMBER))
                .thenReturn(Optional.of(account));
    }

    private void givenProviderReturns(PaymentOutcome outcome, String token) {
        when(paymentProviderClient.investigate(ACCOUNT_NUMBER, REFERENCE))
                .thenReturn(new PaymentProviderResult(outcome, token));
    }

    private void givenPersistenceSavesInvestigation() {
        when(persistenceService.save(any(), any(), anyString(), any(), anyBoolean()))
                .thenAnswer(invocation -> new PaymentInvestigation(
                        invocation.<Tenant>getArgument(0),
                        invocation.<Account>getArgument(1),
                        invocation.<String>getArgument(2),
                        invocation.<PaymentOutcome>getArgument(3),
                        invocation.<Boolean>getArgument(4)
                ));
    }
}
