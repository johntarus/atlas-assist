
package com.dlight.atlasassist.supportcase.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateSupportCaseRequest(

        @NotNull(message = "Investigation ID is required")
        UUID investigationId,

        @NotBlank(message = "Idempotency key is required")
        @Size(max = 150, message = "Idempotency key cannot exceed 150 characters")
        String idempotencyKey,

        @NotBlank(message = "Description is required")
        @Size(max = 5000, message = "Description cannot exceed 5000 characters")
        String description

) {}
