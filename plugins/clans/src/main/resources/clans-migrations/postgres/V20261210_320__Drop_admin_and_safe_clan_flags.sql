-- Admin and safe clans were replaced by zones, and V20260530_1 deleted every clan that set either flag. Nothing reads
-- or writes them since.
ALTER TABLE clans
    DROP COLUMN IF EXISTS admin,
    DROP COLUMN IF EXISTS safe;
