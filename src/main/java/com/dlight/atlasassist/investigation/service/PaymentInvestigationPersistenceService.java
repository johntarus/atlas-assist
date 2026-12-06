
package com.dlight.atlasassist.investigation.service;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.investigation.repository.PaymentInvestigationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentInvestigationPersistenceService {

    private final PaymentInvestigationRepository investigationRepository;

    public PaymentInvestigationPersistenceService(
            PaymentInvestigationRepository investigationRepository
    ) {
        this.investigationRepository = investigationRepository;
    }

    /**
     * Saves the investigation for an account the caller has already loaded
     * for the same tenant, so the account is not looked up a second time.
     */
    @Transactional
    public PaymentInvestigation save(
            Tenant tenant,
            Account account,
            String paymentReference,
            PaymentOutcome outcome,
            boolean supportCaseEligible
    ) {
        PaymentInvestigation investigation = new PaymentInvestigation(
                tenant,
                account,
                paymentReference,
                outcome,
                supportCaseEligible
        );

        return investigationRepository.save(investigation);
    }
}
