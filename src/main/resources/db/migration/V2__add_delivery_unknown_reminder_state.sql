-- Preserve the already-applied V1 migration. Replace its reminder state CHECK
-- constraint in a forward-only migration so ambiguous SMTP outcomes have
-- their own persisted state, distinct from a definite delivery failure.
SET @reminder_state_check = (
    SELECT tc.CONSTRAINT_NAME
    FROM information_schema.TABLE_CONSTRAINTS tc
    JOIN information_schema.CHECK_CONSTRAINTS cc
      ON cc.CONSTRAINT_SCHEMA = tc.CONSTRAINT_SCHEMA
     AND cc.CONSTRAINT_NAME = tc.CONSTRAINT_NAME
    WHERE tc.CONSTRAINT_SCHEMA = DATABASE()
      AND tc.TABLE_NAME = 'reminder_log'
      AND tc.CONSTRAINT_TYPE = 'CHECK'
      AND LOWER(cc.CHECK_CLAUSE) LIKE '%state%'
    LIMIT 1
);

SET @drop_reminder_state_check = CONCAT(
    'ALTER TABLE reminder_log DROP CHECK `', @reminder_state_check, '`'
);
PREPARE drop_reminder_state_check_stmt FROM @drop_reminder_state_check;
EXECUTE drop_reminder_state_check_stmt;
DEALLOCATE PREPARE drop_reminder_state_check_stmt;

ALTER TABLE reminder_log
    ADD CONSTRAINT chk_reminder_log_state
    CHECK (state IN ('READY','SENDING','RETRY_WAIT','SENT','FAILED','DELIVERY_UNKNOWN'));
