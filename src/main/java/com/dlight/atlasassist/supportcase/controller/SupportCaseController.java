
package com.dlight.atlasassist.supportcase.controller;

import com.dlight.atlasassist.config.security.TenantPrincipal;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseRequest;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseResult;
import com.dlight.atlasassist.supportcase.dto.SupportCaseResponse;
import com.dlight.atlasassist.supportcase.dto.SupportCaseSummaryResponse;
import com.dlight.atlasassist.supportcase.service.SupportCaseService;
import jakarta.validation.Valid;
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
public class SupportCaseController {

    private final SupportCaseService supportCaseService;

    public SupportCaseController(SupportCaseService supportCaseService) {
        this.supportCaseService = supportCaseService;
    }

    /**
     * Create a support case.
     */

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


    /**
     * Retrieve a support case by ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<SupportCaseResponse> getById(
            @PathVariable UUID id,
            @AuthenticationPrincipal TenantPrincipal principal) {

        SupportCaseResponse response = supportCaseService.getById(
                id,
                principal.tenant()
        );

        return ResponseEntity.ok(response);
    }

    /**
     * Retrieve paginated support cases for the authenticated tenant.
     */
    @GetMapping
    public ResponseEntity<Page<SupportCaseSummaryResponse>> getAll(
            @AuthenticationPrincipal TenantPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        // Protect the API from invalid or excessively large page sizes.
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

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
