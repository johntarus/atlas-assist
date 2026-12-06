package com.dlight.atlasassist.account.entity;

import com.dlight.atlasassist.common.Tenant;
import jakarta.persistence.*;
import lombok.Getter;

import java.util.Locale;
import java.util.Objects;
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
    /** Accepted account number format, used to validate API input. */
    public static final String ACCOUNT_NUMBER_REGEX = "^[A-Za-z0-9-]{3,50}$";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50, updatable = false)
    private Tenant tenant;

    @Column(name = "account_number", nullable = false, length = 100, updatable = false)
    private String accountNumber;

    @Column(name = "customer_name", nullable = false, length = 150)
    private String customerName;

    @Column(nullable = false, length = 3)
    private String currency;

    protected Account() {
    }

    public Account(
            Tenant tenant,
            String accountNumber,
            String customerName,
            String currency
    ) {
        this.tenant = Objects.requireNonNull(tenant);
        this.accountNumber = normalizeAccountNumber(requireText(accountNumber, "Account number"));
        this.customerName = requireText(customerName, "Customer name");
        this.currency = validateCurrency(currency);
    }

    /**
     * The canonical form of an account number: trimmed and upper-case.
     * Every lookup and every stored account uses it, so "acc-001" and "ACC-001" match.
     */
    public static String normalizeAccountNumber(String accountNumber) {
        return accountNumber.trim().toUpperCase(Locale.ROOT);
    }

    private String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " is required"
            );
        }

        return value.trim();
    }

    private String validateCurrency(String currency) {
        String value = requireText(currency, "Currency").toUpperCase(Locale.ROOT);

        if (!value.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException(
                    "Currency must be a three-letter code"
            );
        }

        return value;
    }
}
