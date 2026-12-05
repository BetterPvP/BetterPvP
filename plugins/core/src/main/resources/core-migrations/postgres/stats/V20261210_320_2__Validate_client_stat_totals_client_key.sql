-- V20261210_320 added this key unchecked. Every row already had its client under the key it replaced, so this finds
-- nothing, and it only blocks other changes to the table's definition while it scans.
DO $$
BEGIN
    IF EXISTS (SELECT 1
               FROM pg_constraint
               WHERE conrelid = to_regclass('client_stat_totals')
                 AND conname = 'fk_client_stat_totals_client'
                 AND NOT convalidated) THEN
        ALTER TABLE client_stat_totals VALIDATE CONSTRAINT fk_client_stat_totals_client;
    END IF;
END
$$;
