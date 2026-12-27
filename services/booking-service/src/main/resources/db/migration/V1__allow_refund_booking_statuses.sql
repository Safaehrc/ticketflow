DO $$
BEGIN
    IF to_regclass('public.bookings') IS NOT NULL THEN
        ALTER TABLE public.bookings DROP CONSTRAINT IF EXISTS bookings_status_check;
        ALTER TABLE public.bookings
            ADD CONSTRAINT bookings_status_check
            CHECK (status IN (
                'PENDING_PAYMENT',
                'CONFIRMED',
                'EXPIRED',
                'CANCELLED',
                'REFUND_PENDING',
                'REFUNDED'
            ));
    END IF;
END;
$$;
