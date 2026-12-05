-- ============================================
-- ACCOUNTS
-- ============================================

CREATE TABLE accounts (
                          id UUID PRIMARY KEY,
                          tenant VARCHAR(50) NOT NULL,
                          account_number VARCHAR(100) NOT NULL,
                          customer_name VARCHAR(150) NOT NULL,
                          currency VARCHAR(3) NOT NULL,

                          CONSTRAINT chk_account_tenant
                              CHECK (tenant IN ('TENANT_A', 'TENANT_B')),

                          CONSTRAINT uq_tenant_account
                              UNIQUE (tenant, account_number),

                          CONSTRAINT uq_account_tenant_id
                              UNIQUE (tenant, id)
);


-- ============================================
-- PAYMENT INVESTIGATIONS
-- ============================================

CREATE TABLE payment_investigations (
                                        id UUID PRIMARY KEY,
                                        tenant VARCHAR(50) NOT NULL,
                                        account_id UUID NOT NULL,
                                        payment_reference VARCHAR(100) NOT NULL,
                                        outcome VARCHAR(50) NOT NULL,
                                        created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                        CONSTRAINT chk_investigation_tenant
                                            CHECK (tenant IN ('TENANT_A', 'TENANT_B')),

                                        CONSTRAINT chk_payment_outcome
                                            CHECK (
                                                outcome IN (
                                                            'APPLIED',
                                                            'PENDING',
                                                            'REVERSED',
                                                            'NOT_FOUND',
                                                            'PROVIDER_UNAVAILABLE'
                                                    )
                                                ),

                                        CONSTRAINT fk_investigation_account
                                            FOREIGN KEY (tenant, account_id)
                                                REFERENCES accounts (tenant, id),

                                        CONSTRAINT uq_investigation_tenant_id
                                            UNIQUE (tenant, id)
);


-- ============================================
-- SUPPORT CASES
-- ============================================

CREATE TABLE support_cases (
                               id UUID PRIMARY KEY,
                               tenant VARCHAR(50) NOT NULL,
                               investigation_id UUID NOT NULL,
                               idempotency_key VARCHAR(150) NOT NULL,
                               payload_hash VARCHAR(64) NOT NULL,
                               status VARCHAR(50) NOT NULL,
                               description TEXT,
                               created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                               CONSTRAINT chk_support_case_tenant
                                   CHECK (tenant IN ('TENANT_A', 'TENANT_B')),

                               CONSTRAINT chk_support_case_status
                                   CHECK (
                                       status IN (
                                                  'OPEN',
                                                  'IN_PROGRESS',
                                                  'RESOLVED',
                                                  'CLOSED'
                                           )
                                       ),

                               CONSTRAINT fk_case_investigation
                                   FOREIGN KEY (tenant, investigation_id)
                                       REFERENCES payment_investigations (tenant, id),

                               CONSTRAINT uq_case_per_investigation
                                   UNIQUE (tenant, investigation_id),

                               CONSTRAINT uq_case_idempotency
                                   UNIQUE (tenant, idempotency_key)
);


-- ============================================
-- INDEXES
-- ============================================

CREATE INDEX idx_accounts_tenant
    ON accounts (tenant);

CREATE INDEX idx_investigations_tenant_created
    ON payment_investigations (tenant, created_at DESC);

CREATE INDEX idx_investigations_account
    ON payment_investigations (tenant, account_id);

CREATE INDEX idx_support_cases_tenant_created
    ON support_cases (tenant, created_at DESC);