-- Whether an account has been opened with its holder's balance. A posting can create an account first, and the
-- opening balance still has to land once. Accounts that already exist count as opened, so none is credited twice.
ALTER TABLE ledger_account ADD COLUMN IF NOT EXISTS opened BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE ledger_account ALTER COLUMN opened SET DEFAULT FALSE;
