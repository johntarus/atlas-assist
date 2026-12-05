
package com.dlight.atlasassist.supportcase.dto;

import com.dlight.atlasassist.supportcase.enums.SupportCaseStatus;

import java.time.Instant;
import java.util.UUID;

public record SupportCaseSummaryResponse(
        UUID id,
        UUID investigationId,
        SupportCaseStatus status,
        String description,
        Instant createdAt
) {}
