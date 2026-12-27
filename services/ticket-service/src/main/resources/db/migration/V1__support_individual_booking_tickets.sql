CREATE TABLE IF NOT EXISTS tickets (
    id VARCHAR(255) PRIMARY KEY,
    booking_reference VARCHAR(255) NOT NULL,
    owner_subject VARCHAR(255),
    ticket_code VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(255),
    issued_at TIMESTAMP WITH TIME ZONE
);

ALTER TABLE tickets ADD COLUMN IF NOT EXISTS ticket_number INTEGER;
ALTER TABLE tickets ADD COLUMN IF NOT EXISTS ticket_count INTEGER;

UPDATE tickets
SET ticket_number = 1
WHERE ticket_number IS NULL;

UPDATE tickets
SET ticket_count = 1
WHERE ticket_count IS NULL;

ALTER TABLE tickets ALTER COLUMN ticket_number SET DEFAULT 1;
ALTER TABLE tickets ALTER COLUMN ticket_number SET NOT NULL;
ALTER TABLE tickets ALTER COLUMN ticket_count SET DEFAULT 1;
ALTER TABLE tickets ALTER COLUMN ticket_count SET NOT NULL;

DO $$
DECLARE
    old_constraint RECORD;
BEGIN
    FOR old_constraint IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'tickets'::regclass
          AND contype = 'u'
          AND pg_get_constraintdef(oid) LIKE 'UNIQUE (booking_reference)%'
    LOOP
        EXECUTE format('ALTER TABLE tickets DROP CONSTRAINT %I', old_constraint.conname);
    END LOOP;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'tickets'::regclass
          AND conname = 'uk_tickets_booking_ticket_number'
    ) THEN
        ALTER TABLE tickets
            ADD CONSTRAINT uk_tickets_booking_ticket_number
            UNIQUE (booking_reference, ticket_number);
    END IF;
END $$;
