-- flyway:executeInTransaction=false
-- Each module loads its item UUIDs by realm and namespace when it starts.
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_uuiditems_realm_namespace ON uuiditems (realm, namespace);
