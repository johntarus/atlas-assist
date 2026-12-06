
package com.dlight.atlasassist.investigation.controller;

import com.dlight.atlasassist.config.security.TenantPrincipal;
import com.dlight.atlasassist.exception.ApiErrorResponse;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationRequest;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationResponse;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.investigation.service.PaymentInvestigationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payment-investigations")
@Tag(
        name = "Payment Investigations",
        description = "Investigate a payment reference with the mock payment provider"
)
public class PaymentInvestigationController {

    private final PaymentInvestigationService investigationService;

    public PaymentInvestigationController(
            PaymentInvestigationService investigationService
    ) {
        this.investigationService = investigationService;
    }

    @Operation(
            summary = "Investigate a payment",
            description = """
                    Checks a payment reference for an account of the authenticated tenant and
                    saves the result as a new investigation.

                    | Outcome | Token | Support case |
                    |---|---|---|
                    | APPLIED, token available | Returned | Not eligible |
                    | APPLIED, token missing | — | Eligible (review) |
                    | PENDING | — | Not eligible: advise waiting |
                    | REVERSED | — | Eligible (review) |
                    | NOT_FOUND | — | Eligible (missing payment) |
                    | PROVIDER_UNAVAILABLE | — | Not eligible: advise retrying (HTTP 503) |

                    Demo references for ACC-001 (tenant A): PAY-APPLIED-TOKEN-001,
                    PAY-APPLIED-NO-TOKEN-001, PAY-PENDING-001, PAY-REVERSED-001.
                    Any reference starting with PAY-UNAVAILABLE simulates a provider outage;
                    any other unknown reference is NOT_FOUND."""
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Investigation completed",
                    content = @Content(schema = @Schema(implementation = PaymentInvestigationResponse.class))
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
                    description = "Account not found for the authenticated tenant",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Payment provider unavailable. The body is an investigation with "
                            + "outcome PROVIDER_UNAVAILABLE; the payment is not reported as missing.",
                    content = @Content(schema = @Schema(implementation = PaymentInvestigationResponse.class))
            )
    })
    @PostMapping
    public ResponseEntity<PaymentInvestigationResponse> investigate(
            @Valid @RequestBody PaymentInvestigationRequest request,
            @AuthenticationPrincipal TenantPrincipal principal
    ) {
        PaymentInvestigationResponse response =
                investigationService.investigate(request, principal.tenant());

        if (response.outcome() == PaymentOutcome.PROVIDER_UNAVAILABLE) {
            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(response);
        }

        return ResponseEntity.ok(response);
    }
}
