package com.dlight.atlasassist.account.entity;

import com.dlight.atlasassist.config.security.Tenant;
import jakarta.persistence.*;
import lombok.Getter;

import java.util.UUID;

@Entity
@Getter
@Table(
        name = "accounts",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_tenant_account",
                        columnNames = {"tenant", "account_number"}
                ),
                @UniqueConstraint(
                        name = "uq_account_tenant_id",
                        columnNames = {"tenant", "id"}
                )
        }
)

public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Tenant tenant;

    @Column(name = "account_number", nullable = false, length = 100)
    private String accountNumber;

    @Column(name = "customer_name", nullable = false, length = 150)
    private String customerName;

    @Column(nullable = false, length = 3)
    private String currency;

    protected Account() {
    }

    public Account(Tenant tenant, String accountNumber, String customerName, String currency) {
        this.tenant = tenant;
        this.accountNumber = accountNumber;
        this.customerName = customerName;
        this.currency = currency;

    }
}
