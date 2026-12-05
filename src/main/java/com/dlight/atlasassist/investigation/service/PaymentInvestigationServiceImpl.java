
package com.dlight.atlasassist.investigation.service;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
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
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentInvestigationServiceImpl
        implements PaymentInvestigationService {

    private final AccountRepository accountRepository;
    private final PaymentInvestigationRepository investigationRepository;
    private final PaymentProviderClient paymentProviderClient;
    private final SupportCaseEligibilityPolicy eligibilityPolicy;

    public PaymentInvestigationServiceImpl(
            AccountRepository accountRepository,
            PaymentInvestigationRepository investigationRepository,
            PaymentProviderClient paymentProviderClient,
            SupportCaseEligibilityPolicy eligibilityPolicy
    ) {
        this.accountRepository = accountRepository;
        this.investigationRepository = investigationRepository;
        this.paymentProviderClient = paymentProviderClient;
        this.eligibilityPolicy = eligibilityPolicy;
    }

    @Override
    @Transactional
    public PaymentInvestigationResponse investigate(
            PaymentInvestigationRequest request,
            Tenant tenant
    ) {
        Account account = accountRepository
                .findByTenantAndAccountNumber(tenant, request.accountNumber())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Account not found"));

        PaymentProviderResult providerResult =
                paymentProviderClient.investigate(request.paymentReference());

        boolean tokenAvailable = providerResult.paymentToken() != null
                && !providerResult.paymentToken().isBlank();

        boolean supportCaseEligible = eligibilityPolicy.isEligible(
                providerResult.outcome(),
                tokenAvailable
        );

        PaymentInvestigation investigation = new PaymentInvestigation(
                tenant,
                account,
                request.paymentReference(),
                providerResult.outcome(),
                supportCaseEligible
        );

        PaymentInvestigation saved =
                investigationRepository.save(investigation);

        boolean eligible = eligibilityPolicy.isEligible(
                providerResult.outcome(),
                tokenAvailable
        );

        return new PaymentInvestigationResponse(
                saved.getId(),
                account.getAccountNumber(),
                saved.getPaymentReference(),
                saved.getOutcome(),
                providerResult.paymentToken(),
                eligible,
                recommendationFor(providerResult.outcome(), eligible),
                saved.getCreatedAt()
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
