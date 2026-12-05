package com.dlight.atlasassist.investigation.dto;

import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import java.time.Instant;
import java.util.UUID;

public record PaymentInvestigationResponse(
        UUID id,
        String accountNumber,
        String paymentReference,
        PaymentOutcome outcome,
        String paymentToken,
        boolean supportCaseEligible,
        String recommendation,
        Instant createdAt
) {}