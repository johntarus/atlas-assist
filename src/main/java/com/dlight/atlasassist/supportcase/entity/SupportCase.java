
package com.dlight.atlasassist.supportcase.entity;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import com.dlight.atlasassist.supportcase.enums.SupportCaseStatus;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Getter
@Table(
        name = "support_cases",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_case_per_investigation",
                        columnNames = {"tenant", "investigation_id"}
                ),
                @UniqueConstraint(
                        name = "uq_case_idempotency",
                        columnNames = {"tenant", "idempotency_key"}
                )
        }
)
public class SupportCase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tenant", nullable = false, length = 50)
    private Tenant tenant;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    // Tenant-scoped FK (tenant, investigation_id) is enforced by fk_case_investigation in the DB;
    // the constructor guarantees tenant == investigation.tenant.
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

    @Version
    private Integer version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SupportCase() {}

    public SupportCase(
            Tenant tenant,
            PaymentInvestigation investigation,
            String idempotencyKey,
            String payloadHash,
            String description
    ) {
        Objects.requireNonNull(tenant, "Tenant is required");
        Objects.requireNonNull(investigation, "Investigation is required");

        if (tenant != investigation.getTenant()) {
            throw new IllegalArgumentException(
                    "Support case and investigation must belong to the same tenant"
            );
        }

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

    public void transitionTo(SupportCaseStatus newStatus) {

        boolean allowed = switch (this.status) {
            case OPEN ->
                    newStatus == SupportCaseStatus.IN_PROGRESS;

            case IN_PROGRESS ->
                    newStatus == SupportCaseStatus.RESOLVED
                            || newStatus == SupportCaseStatus.CLOSED;

            case RESOLVED ->
                    newStatus == SupportCaseStatus.CLOSED;

            case CLOSED -> false;
        };

        if (!allowed) {
            throw new IllegalStateException(
                    "Invalid support case transition: "
                            + status + " -> " + newStatus
            );
        }

        this.status = newStatus;
    }
}
