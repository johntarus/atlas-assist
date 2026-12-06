package com.dlight.atlasassist.investigation.service;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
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
public class PaymentInvestigationServiceImpl implements PaymentInvestigationService {

    private static final Logger log = LoggerFactory.getLogger(PaymentInvestigationServiceImpl.class);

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
        String accountNumber = request.accountNumber().trim().toUpperCase(Locale.ROOT);
        String paymentReference = request.paymentReference().trim();

        // 1. Fetch the account (proves tenant ownership and loads the entity for response)
        Account account = accountRepository
                .findByTenantAndAccountNumber(tenant, accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

        PaymentProviderResult providerResult;
        try {
            // 2. Call provider scoped to the account
            providerResult = paymentProviderClient.investigate(account.getAccountNumber(), paymentReference);
        } catch (RuntimeException ex) {
            log.warn("Payment provider call failed; treating as unavailable", ex);
            providerResult = new PaymentProviderResult(PaymentOutcome.PROVIDER_UNAVAILABLE, null);
        }

        boolean tokenAvailable = providerResult.paymentToken() != null && !providerResult.paymentToken().isBlank();
        boolean supportCaseEligible = eligibilityPolicy.isEligible(providerResult.outcome(), tokenAvailable);

        // 3. Save the new investigation in a separate short transaction
        PaymentInvestigation saved = persistenceService.save(
                tenant,
                accountNumber,
                paymentReference,
                providerResult.outcome(),
                supportCaseEligible
        );

        // 4. Only return the token if APPLIED and a token is actually available
        String token = providerResult.outcome() == PaymentOutcome.APPLIED && tokenAvailable
                ? providerResult.paymentToken()
                : null;

        // 5. Pass the already-loaded 'account' object to avoid LazyInitializationException
        return mapToResponse(saved, account.getAccountNumber(), token);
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
                recommendationFor(investigation.getOutcome(), investigation.isSupportCaseEligible()),
                investigation.getCreatedAt()
        );
    }

    private String recommendationFor(PaymentOutcome outcome, boolean eligible) {
        return switch (outcome) {
            case APPLIED -> eligible ? "Payment was applied, but no token is available. A support case may be created." : "Payment was successfully applied. Share the payment token with the customer.";
            case PENDING -> "Payment is still pending. Advise the customer to wait before retrying.";
            case REVERSED -> "Payment was reversed. A support case may be created for review.";
            case NOT_FOUND -> "Payment reference was not found. A support case may be created for investigation.";
            case PROVIDER_UNAVAILABLE -> "Payment provider is temporarily unavailable. Retry the investigation later.";
        };
    }
}