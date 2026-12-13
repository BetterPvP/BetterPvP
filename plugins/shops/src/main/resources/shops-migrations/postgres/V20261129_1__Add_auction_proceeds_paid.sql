-- Proceeds owed to a seller stay owed until they land, so the auction house can pay them again
ALTER TABLE auctions ADD COLUMN IF NOT EXISTS proceeds_paid BOOLEAN NOT NULL DEFAULT TRUE;
