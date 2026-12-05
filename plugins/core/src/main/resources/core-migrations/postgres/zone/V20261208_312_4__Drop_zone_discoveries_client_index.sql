-- flyway:executeInTransaction=false
-- uk_zone_discovery (client, zone_id) starts with client, so it answers the lookups by client.
DROP INDEX CONCURRENTLY IF EXISTS idx_zone_discoveries_client;
