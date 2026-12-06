
package com.dlight.atlasassist.supportcase.controller;

import com.dlight.atlasassist.config.security.TenantPrincipal;
import com.dlight.atlasassist.exception.ApiErrorResponse;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseRequest;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseResult;
import com.dlight.atlasassist.supportcase.dto.SupportCaseResponse;
import com.dlight.atlasassist.supportcase.dto.SupportCaseSummaryResponse;
import com.dlight.atlasassist.supportcase.service.SupportCaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/support-cases")
@Tag(
        name = "Support Cases",
        description = "Create, retrieve and list support cases for eligible investigations"
)
public class SupportCaseController {

    private final SupportCaseService supportCaseService;

    public SupportCaseController(SupportCaseService supportCaseService) {
        this.supportCaseService = supportCaseService;
    }

    @Operation(
            summary = "Create a support case",
            description = """
                    Creates a case from an eligible investigation of the authenticated tenant.
                    Each investigation can have at most one case.

                    Idempotency, per tenant: sending the same `idempotencyKey` with the same payload
                    returns the existing case with 200. The same key with a different
                    `investigationId` or `description` returns 409."""
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Support case created",
                    content = @Content(schema = @Schema(implementation = SupportCaseResponse.class))
            ),
            @ApiResponse(
                    responseCode = "200",
                    description = "Idempotent retry: the existing case for this key and payload",
                    content = @Content(schema = @Schema(implementation = SupportCaseResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Missing or invalid bearer token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Investigation not found for the authenticated tenant",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Investigation not eligible, a case already exists for it, "
                            + "or the idempotency key was reused with a different payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    @PostMapping
    public ResponseEntity<SupportCaseResponse> create(
            @Valid @RequestBody CreateSupportCaseRequest request,
            @AuthenticationPrincipal TenantPrincipal principal
    ) {
        CreateSupportCaseResult result = supportCaseService.create(
                request,
                principal.tenant()
        );

        HttpStatus status = result.created()
                ? HttpStatus.CREATED
                : HttpStatus.OK;

        return ResponseEntity
                .status(status)
                .body(result.supportCase());
    }

    @Operation(
            summary = "Get a support case",
            description = "Retrieves a support case of the authenticated tenant by its ID."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Support case found",
                    content = @Content(schema = @Schema(implementation = SupportCaseResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "ID is not a valid UUID",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Missing or invalid bearer token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Support case not found for the authenticated tenant",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<SupportCaseResponse> getById(
            @Parameter(description = "Support case ID")
            @PathVariable UUID id,
            @AuthenticationPrincipal TenantPrincipal principal) {

        SupportCaseResponse response = supportCaseService.getById(
                id,
                principal.tenant()
        );

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "List support cases",
            description = "Lists the authenticated tenant's support cases, newest first."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "A page of support cases"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid page or size",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Missing or invalid bearer token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    @GetMapping
    public ResponseEntity<Page<SupportCaseSummaryResponse>> getAll(
            @AuthenticationPrincipal TenantPrincipal principal,
            @Parameter(description = "Zero-based page index")
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "page must be 0 or greater")
            int page,
            @Parameter(description = "Page size, 1 to 100")
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "size must be between 1 and 100")
            @Max(value = 100, message = "size must be between 1 and 100")
            int size) {

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<SupportCaseSummaryResponse> response =
                supportCaseService.getAll(principal.tenant(), pageable);

        return ResponseEntity.ok(response);
    }
}
