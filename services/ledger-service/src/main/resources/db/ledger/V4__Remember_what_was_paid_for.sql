-- What an entry paid for, such as a shop trade's item and how many of it. Empty for entries that bought nothing.
ALTER TABLE ledger_entry
    ADD COLUMN IF NOT EXISTS item     TEXT,
    ADD COLUMN IF NOT EXISTS quantity INTEGER;
