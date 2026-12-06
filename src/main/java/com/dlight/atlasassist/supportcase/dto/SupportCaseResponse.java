
package com.dlight.atlasassist.supportcase.dto;

import com.dlight.atlasassist.investigation.enums.CaseType;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.supportcase.enums.SupportCaseStatus;

import java.time.Instant;
import java.util.UUID;

public record SupportCaseResponse(
        UUID id,
        UUID investigationId,
        CaseType caseType,
        String accountNumber,
        String paymentReference,
        PaymentOutcome paymentOutcome,
        String idempotencyKey,
        SupportCaseStatus status,
        String description,
        Instant createdAt,
        Instant updatedAt
) {}
