package com.dlight.atlasassist.investigation.entity;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Getter
@Table(name = "payment_investigations", uniqueConstraints = {
        @UniqueConstraint(name = "uq_investigation_tenant_ref", columnNames = {"tenant", "payment_reference"})
})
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

    @Column(name = "payment_token")
    private String paymentToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private PaymentOutcome outcome;

    @Column(name = "support_case_eligible", nullable = false)
    private boolean supportCaseEligible;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant  createdAt;

    protected PaymentInvestigation() {}

    public PaymentInvestigation(
            Tenant tenant,
            Account account,
            String paymentReference,
            PaymentOutcome outcome,
            boolean supportCaseEligible,
            String paymentToken
    ) {
        this.tenant = Objects.requireNonNull(tenant, "Tenant is required");
        this.account = Objects.requireNonNull(account, "Account is required");

        if (paymentReference == null || paymentReference.isBlank()) {
            throw new IllegalArgumentException("Payment reference is required");
        }

        this.paymentReference = paymentReference.trim();
        this.outcome = Objects.requireNonNull(outcome, "Payment outcome is required");
        this.supportCaseEligible = supportCaseEligible;
        this.paymentToken = paymentToken;
        this.createdAt = Instant.now();
    }
}
