-- flyway:executeInTransaction=false
-- The auction house loads only auctions still on the books: every state but settled and returned. The rest is
-- history, so this index stays small however long the history grows. It runs after V20261209_1, which replaced the
-- delivered and proceeds_paid flags this index was first written against, so a database that had the first version
-- gets it again on the state column.
DROP INDEX CONCURRENTLY IF EXISTS idx_auctions_on_the_books;
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_auctions_on_the_books ON auctions (realm) WHERE state NOT IN ('SETTLED', 'RETURNED');
