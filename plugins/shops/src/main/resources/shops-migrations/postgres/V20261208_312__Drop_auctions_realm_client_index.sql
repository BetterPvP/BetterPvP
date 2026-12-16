-- flyway:executeInTransaction=false
-- Nothing looks auctions up by realm and client. The one read by realm, the auction house load, now uses
-- idx_auctions_on_the_books, so this index only costs writes.
DROP INDEX CONCURRENTLY IF EXISTS auctions_server_season_gamer_index;
