-- flyway:executeInTransaction=false
-- A content's snapshots are read by version, and deleting content cascades to them.
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_content_snapshots_content_version ON content_snapshots (content_id, version);
