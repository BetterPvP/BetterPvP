-- A chunk has one owner and a player one clan in each realm, enforced by Postgres rather than by there being one
-- writer. Each row carries its clan's realm so a unique index can say so. Duplicates left by overlapping writers keep
-- the row written first.
ALTER TABLE clan_territory ADD COLUMN IF NOT EXISTS realm SMALLINT;
UPDATE clan_territory SET realm = clans.realm FROM clans WHERE clans.id = clan_territory.clan;
DELETE FROM clan_territory WHERE id IN (SELECT id FROM (SELECT id, ROW_NUMBER() OVER (PARTITION BY realm, chunk ORDER BY id) AS n FROM clan_territory) ranked WHERE n > 1);
ALTER TABLE clan_territory ALTER COLUMN realm SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS clan_territory_realm_chunk ON clan_territory (realm, chunk);

ALTER TABLE clan_members ADD COLUMN IF NOT EXISTS realm SMALLINT;
UPDATE clan_members SET realm = clans.realm FROM clans WHERE clans.id = clan_members.clan;
DELETE FROM clan_members WHERE id IN (SELECT id FROM (SELECT id, ROW_NUMBER() OVER (PARTITION BY realm, member ORDER BY id) AS n FROM clan_members) ranked WHERE n > 1);
ALTER TABLE clan_members ALTER COLUMN realm SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS clan_members_realm_member ON clan_members (realm, member);
