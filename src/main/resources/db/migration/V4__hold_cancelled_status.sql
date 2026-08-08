-- A ticket the passenger released is not the same event as one that ran out of time,
-- and the refund conversation depends on telling them apart. The status column could
-- only say EXPIRED, so a deliberate release was indistinguishable from a lapse.
ALTER TABLE wallet_holds DROP CONSTRAINT IF EXISTS wallet_holds_status_check;

ALTER TABLE wallet_holds
    ADD CONSTRAINT wallet_holds_status_check
    CHECK (status IN ('ACTIVE', 'SETTLED', 'EXPIRED', 'CANCELLED', 'OWED'));
