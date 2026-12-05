-- A posting's entries are found by posting, and the foreign key is checked against it. The ledger runs this at
-- startup before it answers, so a plain build in the migration's transaction blocks nothing.
CREATE INDEX IF NOT EXISTS ledger_entry_posting ON ledger_entry (posting_id);
