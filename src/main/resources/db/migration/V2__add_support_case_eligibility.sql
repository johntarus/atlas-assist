
ALTER TABLE payment_investigations
    ADD COLUMN support_case_eligible BOOLEAN NOT NULL DEFAULT FALSE;
