
package com.dlight.atlasassist.investigation.controller;

import com.dlight.atlasassist.config.security.TenantPrincipal;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationRequest;
import com.dlight.atlasassist.investigation.dto.PaymentInvestigationResponse;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.investigation.service.PaymentInvestigationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payment-investigations")
public class PaymentInvestigationController {

    private final PaymentInvestigationService investigationService;

    public PaymentInvestigationController(
            PaymentInvestigationService investigationService
    ) {
        this.investigationService = investigationService;
    }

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
