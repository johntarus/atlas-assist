
package com.dlight.atlasassist.supportcase.dto;

import com.dlight.atlasassist.supportcase.enums.SupportCaseStatus;

import java.time.Instant;
import java.util.UUID;

public record SupportCaseResponse(
        UUID id,
        UUID investigationId,
        String idempotencyKey,
        SupportCaseStatus status,
        String description,
        Instant createdAt,
        Instant updatedAt
) {}
