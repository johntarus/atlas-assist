package com.dlight.atlasassist.investigation.entity;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Table(
        name = "payment_investigations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_investigation_tenant_id",
                        columnNames = {"tenant", "id"}
                )
        }
)
public class PaymentInvestigation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(name = "payment_reference", nullable = false, length = 100)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private PaymentOutcome outcome;

    @Column(name = "support_case_eligible", nullable = false)
    private boolean supportCaseEligible;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant  createdAt;

    protected PaymentInvestigation() {}

    public PaymentInvestigation(Tenant tenant, Account account, String paymentReference, PaymentOutcome outcome, boolean supportCaseEligible) {
        this.tenant = tenant;
        this.account = account;
        this.paymentReference = paymentReference;
        this.outcome = outcome;
        this.supportCaseEligible = supportCaseEligible;
        this.createdAt = Instant.now();
    }
}
