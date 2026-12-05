
package com.dlight.atlasassist.common.events;

import com.dlight.atlasassist.common.Tenant;

import java.util.UUID;

public record CaseCreatedEvent(
        UUID caseId,
        Tenant tenant,
        String accountNumber,
        String paymentReference
) {
}
