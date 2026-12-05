
package com.dlight.atlasassist.investigation.service;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationRequest;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationResponse;

public interface PaymentInvestigationService {

    PaymentInvestigationResponse investigate(
            PaymentInvestigationRequest request,
            Tenant tenant
    );
}
