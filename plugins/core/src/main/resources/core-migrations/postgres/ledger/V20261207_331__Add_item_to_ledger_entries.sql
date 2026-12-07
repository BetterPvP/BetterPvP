-- What a movement paid for, such as a shop trade's item and how many of it. Empty for movements that bought nothing.
ALTER TABLE ledger_entries
    ADD COLUMN IF NOT EXISTS item     VARCHAR(128),
    ADD COLUMN IF NOT EXISTS quantity INTEGER;
