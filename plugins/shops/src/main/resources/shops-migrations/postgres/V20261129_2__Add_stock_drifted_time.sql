-- When each item's shared stock last drifted toward its base, so the realm's servers drift it once between them
ALTER TABLE shopitems_dynamic_pricing ADD COLUMN IF NOT EXISTS stock_drifted_time BIGINT NOT NULL DEFAULT 0;
