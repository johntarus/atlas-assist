ALTER TABLE support_cases
    ADD COLUMN case_type VARCHAR(50);

-- Backfill existing cases from their investigation outcome.
UPDATE support_cases sc
SET case_type = CASE
                    WHEN pi.outcome = 'NOT_FOUND' THEN 'MISSING_PAYMENT'
                    ELSE 'REVIEW'
                END
FROM payment_investigations pi
WHERE pi.tenant = sc.tenant
  AND pi.id = sc.investigation_id;

ALTER TABLE support_cases
    ALTER COLUMN case_type SET NOT NULL;

ALTER TABLE support_cases
    ADD CONSTRAINT chk_support_case_type
        CHECK (case_type IN ('REVIEW', 'MISSING_PAYMENT'));
