
package com.dlight.atlasassist.supportcase.service;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.exception.ConflictException;
import com.dlight.atlasassist.exception.ResourceNotFoundException;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.investigation.repository.PaymentInvestigationRepository;
import com.dlight.atlasassist.common.events.CaseCreatedEvent;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseRequest;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseResult;
import com.dlight.atlasassist.supportcase.dto.SupportCaseResponse;
import com.dlight.atlasassist.supportcase.dto.SupportCaseSummaryResponse;
import com.dlight.atlasassist.supportcase.entity.SupportCase;
import com.dlight.atlasassist.supportcase.repository.SupportCaseRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class SupportCaseServiceImpl implements SupportCaseService {

    private final SupportCaseRepository supportCaseRepository;
    private final PaymentInvestigationRepository investigationRepository;
    private final ApplicationEventPublisher eventPublisher;

    public SupportCaseServiceImpl(
            SupportCaseRepository supportCaseRepository,
            PaymentInvestigationRepository investigationRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.supportCaseRepository = supportCaseRepository;
        this.investigationRepository = investigationRepository;
        this.eventPublisher = eventPublisher;

    }

    @Override
    @Transactional
    public CreateSupportCaseResult create(
            CreateSupportCaseRequest request,
            Tenant tenant
    ) {
        String payloadHash = calculatePayloadHash(request);

        var existingCase = supportCaseRepository
                .findByTenantAndIdempotencyKey(
                        tenant,
                        request.idempotencyKey()
                );

        if (existingCase.isPresent()) {
            return returnExistingOrThrow(
                    existingCase.get(),
                    payloadHash
            );
        }

        PaymentInvestigation investigation = investigationRepository
                .findByIdAndTenantForUpdate(
                        request.investigationId(),
                        tenant
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment investigation not found"
                        )
                );

        // Check again after acquiring the investigation lock.
        existingCase = supportCaseRepository
                .findByTenantAndIdempotencyKey(
                        tenant,
                        request.idempotencyKey()
                );

        if (existingCase.isPresent()) {
            return returnExistingOrThrow(
                    existingCase.get(),
                    payloadHash
            );
        }

        if (!investigation.isSupportCaseEligible()) {
            throw new ConflictException(
                    "This payment investigation is not eligible for a support case"
            );
        }

        if (supportCaseRepository.existsByTenantAndInvestigation_Id(
                tenant,
                investigation.getId()
        )) {
            throw new ConflictException(
                    "A support case already exists for this investigation"
            );
        }

        SupportCase supportCase = new SupportCase(
                tenant,
                investigation,
                request.idempotencyKey(),
                payloadHash,
                request.description()
        );

        SupportCase savedCase = supportCaseRepository.saveAndFlush(
                supportCase
        );

        eventPublisher.publishEvent(new CaseCreatedEvent(
                savedCase.getId(),
                savedCase.getTenant(),
                savedCase.getInvestigation().getAccount().getAccountNumber(),
                savedCase.getInvestigation().getPaymentReference()
        ));

        return new CreateSupportCaseResult(
                toResponse(savedCase),
                true
        );
    }

    @Override
    @Transactional(readOnly = true)
    public SupportCaseResponse getById(UUID id, Tenant tenant) {

        SupportCase supportCase = supportCaseRepository
                .findByIdAndTenant(id, tenant)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Support case not found"
                        )
                );

        return toResponse(supportCase);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SupportCaseSummaryResponse> getAll(
            Tenant tenant,
            Pageable pageable
    ) {
        return supportCaseRepository
                .findAllByTenant(tenant, pageable)
                .map(this::toSummaryResponse);
    }

    private CreateSupportCaseResult returnExistingOrThrow(
            SupportCase existingCase,
            String payloadHash
    ) {
        if (!existingCase.getPayloadHash().equals(payloadHash)) {
            throw new ConflictException(
                    "The idempotency key has already been used with a different payload"
            );
        }

        return new CreateSupportCaseResult(
                toResponse(existingCase),
                false
        );
    }

    private String calculatePayloadHash(
            CreateSupportCaseRequest request
    ) {
        String canonicalPayload =
                request.investigationId() + "\n" + request.description();

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    canonicalPayload.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "Unable to calculate request payload hash",
                    exception
            );
        }
    }

    private SupportCaseResponse toResponse(SupportCase supportCase) {
        PaymentInvestigation investigation = supportCase.getInvestigation();

        return new SupportCaseResponse(
                supportCase.getId(),
                investigation.getId(),
                supportCase.getCaseType(),
                investigation.getAccount().getAccountNumber(),
                investigation.getPaymentReference(),
                investigation.getOutcome(),
                supportCase.getIdempotencyKey(),
                supportCase.getStatus(),
                supportCase.getDescription(),
                supportCase.getCreatedAt(),
                supportCase.getUpdatedAt()
        );
    }

    private SupportCaseSummaryResponse toSummaryResponse(
            SupportCase supportCase
    ) {
        return new SupportCaseSummaryResponse(
                supportCase.getId(),
                supportCase.getInvestigation().getId(),
                supportCase.getStatus(),
                supportCase.getDescription(),
                supportCase.getCreatedAt()
        );
    }
}
