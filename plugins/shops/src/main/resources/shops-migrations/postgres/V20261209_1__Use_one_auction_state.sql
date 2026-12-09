-- One state per auction in place of the sold, cancelled, delivered and proceeds_paid flags. Every change moves an
-- auction from one state to the next, guarded on the state it leaves.
ALTER TABLE auctions ADD COLUMN IF NOT EXISTS state TEXT NOT NULL DEFAULT 'LISTED';

UPDATE auctions SET state = CASE
    WHEN cancelled AND delivered THEN 'RETURNED'
    WHEN cancelled THEN 'WITHDRAWN'
    WHEN sold AND delivered AND proceeds_paid THEN 'SETTLED'
    WHEN sold AND delivered THEN 'DELIVERED'
    -- The seller was paid before the buyer had the item. Paying again under the same reference moves nothing
    WHEN sold AND proceeds_paid THEN 'PAID'
    -- Whether the buyer's payment landed was never stored, so it is sent again under its reference
    WHEN sold THEN 'CLAIMED'
    ELSE 'LISTED'
END;

ALTER TABLE auctions ADD CONSTRAINT auctions_state_check
    CHECK (state IN ('LISTED', 'CLAIMED', 'PAID', 'DELIVERED', 'SETTLED', 'WITHDRAWN', 'RETURNED'));

ALTER TABLE auctions
    DROP COLUMN sold,
    DROP COLUMN cancelled,
    DROP COLUMN delivered,
    DROP COLUMN proceeds_paid;
