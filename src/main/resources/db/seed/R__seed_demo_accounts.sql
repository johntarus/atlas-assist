-- ============================================
-- DEMO DATA (fictional, no real customer data)
-- ============================================
-- Repeatable migration: Flyway re-applies it whenever this file changes.
-- ON CONFLICT makes it safe to run against a database that already has the rows.
--
-- Loaded from classpath:db/seed, which the application includes in
-- spring.flyway.locations. Integration tests use only classpath:db/migration
-- so they can create their own fixtures.
--
-- Account numbers match the fixtures in MockPaymentProviderClient:
--   ACC-001 (TENANT_A): PAY-APPLIED-TOKEN-001, PAY-APPLIED-NO-TOKEN-001,
--                       PAY-PENDING-001, PAY-REVERSED-001
--   ACC-002 (TENANT_B): PAY-APPLIED-TOKEN-002, PAY-PENDING-002,
--                       PAY-REVERSED-002

INSERT INTO accounts (id, tenant, account_number, customer_name, currency)
VALUES
    ('a0000000-0000-0000-0000-000000000001', 'TENANT_A', 'ACC-001', 'Demo Customer One', 'KES'),
    ('b0000000-0000-0000-0000-000000000002', 'TENANT_B', 'ACC-002', 'Demo Customer Two', 'KES')
ON CONFLICT DO NOTHING;
