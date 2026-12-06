package com.dlight.atlasassist.investigation.service;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.exception.ResourceNotFoundException;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.investigation.repository.PaymentInvestigationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentInvestigationPersistenceService {

    private final AccountRepository accountRepository;
    private final PaymentInvestigationRepository investigationRepository;

    public PaymentInvestigationPersistenceService(
            AccountRepository accountRepository,
            PaymentInvestigationRepository investigationRepository
    ) {
        this.accountRepository = accountRepository;
        this.investigationRepository = investigationRepository;
    }

    @Transactional
    public PaymentInvestigation save(
            Tenant tenant,
            String accountNumber,
            String paymentReference,
            PaymentOutcome outcome,
            boolean supportCaseEligible,
            String paymentToken
    ) {
        // Fetch the account within this transaction to ensure it's managed by Hibernate
        Account account = accountRepository
                .findByTenantAndAccountNumber(tenant, accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

        PaymentInvestigation investigation = new PaymentInvestigation(
                tenant,
                account,
                paymentReference,
                outcome,
                supportCaseEligible,
                paymentToken
        );

        return investigationRepository.save(investigation);
    }
}