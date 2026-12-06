
package com.dlight.atlasassist.investigation.service;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.exception.PaymentProviderUnavailableException;
import com.dlight.atlasassist.exception.ResourceNotFoundException;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationRequest;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationResponse;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.paymentprovider.PaymentProviderClient;
import com.dlight.atlasassist.paymentprovider.PaymentProviderResult;
import com.dlight.atlasassist.supportcase.policy.SupportCaseEligibilityPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class PaymentInvestigationServiceImpl
        implements PaymentInvestigationService {

    private static final Logger log =
            LoggerFactory.getLogger(PaymentInvestigationServiceImpl.class);

    private final AccountRepository accountRepository;
    private final PaymentProviderClient paymentProviderClient;
    private final SupportCaseEligibilityPolicy eligibilityPolicy;
    private final PaymentInvestigationPersistenceService persistenceService;

    public PaymentInvestigationServiceImpl(
            AccountRepository accountRepository,
            PaymentProviderClient paymentProviderClient,
            SupportCaseEligibilityPolicy eligibilityPolicy,
            PaymentInvestigationPersistenceService persistenceService
    ) {
        this.accountRepository = accountRepository;
        this.paymentProviderClient = paymentProviderClient;
        this.eligibilityPolicy = eligibilityPolicy;
        this.persistenceService = persistenceService;
    }

    @Override
    public PaymentInvestigationResponse investigate(
            PaymentInvestigationRequest request,
            Tenant tenant
    ) {

        // 1. Normalize input.
        String accountNumber = request.accountNumber()
                .trim()
                .toUpperCase(Locale.ROOT);

        String paymentReference = request.paymentReference().trim();

        // 2. Verify that the account belongs to the authenticated tenant.
        Account account = accountRepository
                .findByTenantAndAccountNumber(tenant, accountNumber)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Account not found")
                );

        // 3. Investigate the payment with the external provider.
        PaymentProviderResult providerResult;

        try {
            providerResult = paymentProviderClient.investigate(
                    account.getAccountNumber(),
                    paymentReference
            );

        } catch (PaymentProviderUnavailableException exception) {

            // The provider could not process the investigation.
            // Do not treat this as a missing payment.
            log.warn("Payment provider is unavailable");

            providerResult = new PaymentProviderResult(
                    PaymentOutcome.PROVIDER_UNAVAILABLE,
                    null
            );
        }

        // 4. Protect against an invalid provider implementation response.
        if (providerResult == null) {
            throw new IllegalStateException(
                    "Payment provider returned an invalid response"
            );
        }

        // 5. Determine whether a payment token is available.
        boolean tokenAvailable =
                providerResult.paymentToken() != null
                        && !providerResult.paymentToken().isBlank();

        // 6. Apply support-case eligibility business rules.
        boolean supportCaseEligible = eligibilityPolicy.isEligible(
                providerResult.outcome(),
                tokenAvailable
        );

        // 7. Persist the investigation in a separate short transaction.
        // This also persists PROVIDER_UNAVAILABLE outcomes.
        PaymentInvestigation saved = persistenceService.save(
                tenant,
                accountNumber,
                paymentReference,
                providerResult.outcome(),
                supportCaseEligible
        );

        // 8. Only expose the token for an applied payment with a valid token.
        String token = providerResult.outcome() == PaymentOutcome.APPLIED
                && tokenAvailable
                ? providerResult.paymentToken()
                : null;

        // 9. Map the persisted investigation to the API response.
        return mapToResponse(
                saved,
                account.getAccountNumber(),
                token
        );
    }

    private PaymentInvestigationResponse mapToResponse(
            PaymentInvestigation investigation,
            String accountNumber,
            String token
    ) {
        return new PaymentInvestigationResponse(
                investigation.getId(),
                accountNumber,
                investigation.getPaymentReference(),
                investigation.getOutcome(),
                token,
                investigation.isSupportCaseEligible(),
                recommendationFor(
                        investigation.getOutcome(),
                        investigation.isSupportCaseEligible()
                ),
                investigation.getCreatedAt()
        );
    }

    private String recommendationFor(
            PaymentOutcome outcome,
            boolean eligible
    ) {
        return switch (outcome) {

            case APPLIED -> eligible
                    ? "Payment was applied, but no token is available. A support case may be created."
                    : "Payment was successfully applied. Share the payment token with the customer.";

            case PENDING ->
                    "Payment is still pending. Advise the customer to wait before retrying.";

            case REVERSED ->
                    "Payment was reversed. A support case may be created for review.";

            case NOT_FOUND ->
                    "Payment reference was not found. A support case may be created for investigation.";

            case PROVIDER_UNAVAILABLE ->
                    "Payment provider is temporarily unavailable. Retry the investigation later.";
        };
    }
}
