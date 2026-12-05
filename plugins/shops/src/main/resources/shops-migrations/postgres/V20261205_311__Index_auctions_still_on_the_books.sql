-- flyway:executeInTransaction=false
-- The auction house loads only auctions still on the books: not yet delivered, or delivered but not yet paid out.
-- The rest is history, so this index stays small however long the history grows.
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_auctions_on_the_books ON auctions (realm) WHERE NOT (delivered AND proceeds_paid);
