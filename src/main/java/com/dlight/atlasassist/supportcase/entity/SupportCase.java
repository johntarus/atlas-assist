package com.dlight.atlasassist.supportcase.entity;

import com.dlight.atlasassist.config.security.Tenant;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.supportcase.enums.SupportCaseStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

public class SupportCase {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Tenant tenant;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "investigation_id", nullable = false)
    private PaymentInvestigation investigation;

    @Column(name = "idempotency_key", nullable = false, length = 150)
    private String idempotencyKey;

    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private SupportCaseStatus status;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at",  nullable = false)
    private Instant updatedAt;

    protected SupportCase() {}

    public SupportCase(Tenant tenant,
                       PaymentInvestigation investigation,
                       String idempotencyKey,
                       String payloadHash,
                       String description){
        this.tenant = tenant;
        this.investigation = investigation;
        this.idempotencyKey = idempotencyKey;
        this.payloadHash = payloadHash;
        this.description = description;
        this.status = SupportCaseStatus.OPEN;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    protected void preUpdate() {
        this.updatedAt = Instant.now();
    }
}
