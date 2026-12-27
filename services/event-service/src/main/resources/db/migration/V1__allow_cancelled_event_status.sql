DO $$
BEGIN
    IF to_regclass('public.events') IS NOT NULL THEN
        ALTER TABLE public.events DROP CONSTRAINT IF EXISTS events_status_check;
        ALTER TABLE public.events
            ADD CONSTRAINT events_status_check
            CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED', 'CANCELLED', 'ARCHIVED'));
    END IF;
END;
$$;
