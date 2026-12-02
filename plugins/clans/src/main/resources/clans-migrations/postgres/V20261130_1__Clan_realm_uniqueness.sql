-- A chunk has one owner and a player one clan in each realm, enforced by Postgres rather than by there being one
-- writer. Each row takes its own clan's realm, which every row has, as rows cascade away with their clan.
--
-- Rows that two overlapping writers left behind would break the unique indexes, so before they are made the duplicates
-- are resolved: the row with the lowest id, the one written first, is kept. Every row dropped is copied to
-- clan_dropped_duplicates first, so it can be looked at or put back by hand.
CREATE TABLE IF NOT EXISTS clan_dropped_duplicates
(
    id         SERIAL PRIMARY KEY,
    source     VARCHAR(32) NOT NULL,
    row_id     INTEGER     NOT NULL,
    clan       BIGINT      NOT NULL,
    realm      SMALLINT    NOT NULL,
    value      VARCHAR(64) NOT NULL,
    kept_clan  BIGINT      NOT NULL,
    dropped_at TIMESTAMP   NOT NULL DEFAULT now()
);

ALTER TABLE clan_territory ADD COLUMN IF NOT EXISTS realm SMALLINT;
UPDATE clan_territory SET realm = clans.realm FROM clans WHERE clans.id = clan_territory.clan;
INSERT INTO clan_dropped_duplicates (source, row_id, clan, realm, value, kept_clan)
SELECT 'clan_territory', id, clan, realm, chunk, kept FROM (SELECT id, clan, realm, chunk, FIRST_VALUE(clan) OVER (PARTITION BY realm, chunk ORDER BY id) AS kept, ROW_NUMBER() OVER (PARTITION BY realm, chunk ORDER BY id) AS n FROM clan_territory) ranked WHERE n > 1;
DELETE FROM clan_territory WHERE id IN (SELECT id FROM (SELECT id, ROW_NUMBER() OVER (PARTITION BY realm, chunk ORDER BY id) AS n FROM clan_territory) ranked WHERE n > 1);
ALTER TABLE clan_territory ALTER COLUMN realm SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS clan_territory_realm_chunk ON clan_territory (realm, chunk);

ALTER TABLE clan_members ADD COLUMN IF NOT EXISTS realm SMALLINT;
UPDATE clan_members SET realm = clans.realm FROM clans WHERE clans.id = clan_members.clan;
INSERT INTO clan_dropped_duplicates (source, row_id, clan, realm, value, kept_clan)
SELECT 'clan_members', id, clan, realm, member, kept FROM (SELECT id, clan, realm, member, FIRST_VALUE(clan) OVER (PARTITION BY realm, member ORDER BY id) AS kept, ROW_NUMBER() OVER (PARTITION BY realm, member ORDER BY id) AS n FROM clan_members) ranked WHERE n > 1;
DELETE FROM clan_members WHERE id IN (SELECT id FROM (SELECT id, ROW_NUMBER() OVER (PARTITION BY realm, member ORDER BY id) AS n FROM clan_members) ranked WHERE n > 1);
ALTER TABLE clan_members ALTER COLUMN realm SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS clan_members_realm_member ON clan_members (realm, member);
