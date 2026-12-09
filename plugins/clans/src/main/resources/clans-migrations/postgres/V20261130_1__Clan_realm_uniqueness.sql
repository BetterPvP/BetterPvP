-- A chunk has one owner and a player one clan in each realm, enforced by Postgres rather than by there being one
-- writer. Each row takes its own clan's realm, which every row has, as rows cascade away with their clan.
--
-- Rows that two overlapping writers left behind would break the unique indexes, so before they are made the duplicates
-- are resolved. A chunk stays with the clan whose core stands in it, and otherwise with the clan that claimed it first.
-- A player stays in the clan they lead, and otherwise in the one they joined first, and a clan left without a leader
-- has its highest ranked member made leader. Every row dropped is copied to clan_dropped_duplicates first, so it can be
-- looked at or put back by hand.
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
-- The chunk each clan's core stands in, named as claims name chunks. A home stored as world, x, y, z, yaw, pitch.
CREATE TEMPORARY TABLE clan_core_chunks AS
SELECT id AS clan, split_part(home, ', ', 1) || '/ ' || floor(split_part(home, ', ', 2)::numeric / 16)::bigint || '/ ' || floor(split_part(home, ', ', 4)::numeric / 16)::bigint AS chunk
FROM clans
WHERE split_part(home, ', ', 2) ~ '^-?[0-9]+(\.[0-9]+)?$' AND split_part(home, ', ', 4) ~ '^-?[0-9]+(\.[0-9]+)?$';
CREATE TEMPORARY TABLE clan_territory_ranked AS
SELECT t.id, t.clan, t.realm, t.chunk, FIRST_VALUE(t.clan) OVER claims AS kept, ROW_NUMBER() OVER claims AS n
FROM clan_territory t LEFT JOIN clan_core_chunks core ON core.clan = t.clan AND core.chunk = t.chunk
WINDOW claims AS (PARTITION BY t.realm, t.chunk ORDER BY core.clan IS NOT NULL DESC, t.id);
INSERT INTO clan_dropped_duplicates (source, row_id, clan, realm, value, kept_clan)
SELECT 'clan_territory', id, clan, realm, chunk, kept FROM clan_territory_ranked WHERE n > 1;
DELETE FROM clan_territory WHERE id IN (SELECT id FROM clan_territory_ranked WHERE n > 1);
DROP TABLE clan_territory_ranked, clan_core_chunks;
ALTER TABLE clan_territory ALTER COLUMN realm SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS clan_territory_realm_chunk ON clan_territory (realm, chunk);

ALTER TABLE clan_members ADD COLUMN IF NOT EXISTS realm SMALLINT;
UPDATE clan_members SET realm = clans.realm FROM clans WHERE clans.id = clan_members.clan;
CREATE TEMPORARY TABLE clan_members_ranked AS
SELECT id, clan, realm, member, FIRST_VALUE(clan) OVER memberships AS kept, ROW_NUMBER() OVER memberships AS n
FROM clan_members
WINDOW memberships AS (PARTITION BY realm, member ORDER BY rank = 'LEADER' DESC, id);
INSERT INTO clan_dropped_duplicates (source, row_id, clan, realm, value, kept_clan)
SELECT 'clan_members', id, clan, realm, member, kept FROM clan_members_ranked WHERE n > 1;
DELETE FROM clan_members WHERE id IN (SELECT id FROM clan_members_ranked WHERE n > 1);
DROP TABLE clan_members_ranked;
UPDATE clan_members SET rank = 'LEADER'
WHERE id IN (SELECT DISTINCT ON (clan) id FROM clan_members
             WHERE clan NOT IN (SELECT clan FROM clan_members WHERE rank = 'LEADER')
             ORDER BY clan, CASE rank WHEN 'ADMIN' THEN 0 WHEN 'MEMBER' THEN 1 ELSE 2 END, id);
ALTER TABLE clan_members ALTER COLUMN realm SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS clan_members_realm_member ON clan_members (realm, member);
