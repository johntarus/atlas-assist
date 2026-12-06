package com.dlight.atlasassist.investigation.service;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.exception.ConflictException;
import com.dlight.atlasassist.exception.ResourceNotFoundException;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationRequest;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationResponse;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.investigation.repository.PaymentInvestigationRepository;
import com.dlight.atlasassist.paymentprovider.PaymentProviderClient;
import com.dlight.atlasassist.paymentprovider.PaymentProviderResult;
import com.dlight.atlasassist.supportcase.policy.SupportCaseEligibilityPolicy;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

@Service
public class PaymentInvestigationServiceImpl implements PaymentInvestigationService {

    private final AccountRepository accountRepository;
    private final PaymentProviderClient paymentProviderClient;
    private final SupportCaseEligibilityPolicy eligibilityPolicy;
    private final PaymentInvestigationPersistenceService persistenceService;
    private final PaymentInvestigationRepository investigationRepository; // Inject directly for read

    public PaymentInvestigationServiceImpl(
            AccountRepository accountRepository,
            PaymentProviderClient paymentProviderClient,
            SupportCaseEligibilityPolicy eligibilityPolicy,
            PaymentInvestigationPersistenceService persistenceService,
            PaymentInvestigationRepository investigationRepository
    ) {
        this.accountRepository = accountRepository;
        this.paymentProviderClient = paymentProviderClient;
        this.eligibilityPolicy = eligibilityPolicy;
        this.persistenceService = persistenceService;
        this.investigationRepository = investigationRepository;
    }

    @Override
    public PaymentInvestigationResponse investigate(
            PaymentInvestigationRequest request,
            Tenant tenant
    ) {
        String accountNumber = request.accountNumber().trim().toUpperCase(Locale.ROOT);
        String paymentReference = request.paymentReference().trim();

        // 1. PRE-FLIGHT IDEMPOTENCY CHECK (The Short-Circuit)
        Optional<PaymentInvestigation> existing = investigationRepository
                .findByTenantAndPaymentReference(tenant, paymentReference);

        if (existing.isPresent()) {
            PaymentInvestigation investigation = existing.get();

            // Check if the payload changed (different account for same reference)
            if (!investigation.getAccount().getAccountNumber().equals(accountNumber)) {
                throw new ConflictException("This payment reference has already been investigated for a different account.");
            }

            // Return the existing record. Do NOT call the provider. Do NOT save a new record.
            return mapToResponse(investigation);
        }

        // VERIFY ACCOUNT OWNERSHIP
        Account account = accountRepository
                .findByTenantAndAccountNumber(tenant, accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

        // CALL EXTERNAL PROVIDER (Outside DB transaction)
        PaymentProviderResult providerResult = paymentProviderClient.investigate(paymentReference);

        boolean tokenAvailable = providerResult.paymentToken() != null && !providerResult.paymentToken().isBlank();
        boolean supportCaseEligible = eligibilityPolicy.isEligible(providerResult.outcome(), tokenAvailable);

        // SAVE NEW INVESTIGATION (Short transaction)
        PaymentInvestigation saved = persistenceService.save(
                tenant,
                accountNumber,
                paymentReference,
                providerResult.outcome(),
                supportCaseEligible,
                providerResult.paymentToken() // Now saving the token!
        );

        // RETURN RESPONSE
        return mapToResponse(saved);
    }

    private PaymentInvestigationResponse mapToResponse(PaymentInvestigation investigation) {
        return new PaymentInvestigationResponse(
                investigation.getId(),
                investigation.getAccount().getAccountNumber(),
                investigation.getPaymentReference(),
                investigation.getOutcome(),
                investigation.getPaymentToken(),
                investigation.isSupportCaseEligible(),
                recommendationFor(investigation.getOutcome(), investigation.isSupportCaseEligible()),
                investigation.getCreatedAt()
        );
    }

    private String recommendationFor(PaymentOutcome outcome, boolean eligible) {
        return switch (outcome) {
            case APPLIED -> eligible
                    ? "Payment was applied, but no token is available. A support case may be created."
                    : "Payment was successfully applied. Share the payment token with the customer.";
            case PENDING -> "Payment is still pending. Advise the customer to wait before retrying.";
            case REVERSED -> "Payment was reversed. A support case may be created for review.";
            case NOT_FOUND -> "Payment reference was not found. A support case may be created for investigation.";
            case PROVIDER_UNAVAILABLE -> "Payment provider is temporarily unavailable. Retry the investigation later.";
        };
    }
}