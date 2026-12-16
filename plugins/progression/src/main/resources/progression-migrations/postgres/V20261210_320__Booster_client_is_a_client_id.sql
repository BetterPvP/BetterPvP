-- client was an INT, and BoosterRepository saved the client id's low 32 bits. For a client whose id needs more, the row
-- points at no client, or at another player who shares those bits. It becomes a BIGINT keyed to clients, like every
-- other client column.
ALTER TABLE progression_boosters ALTER COLUMN client TYPE BIGINT;

-- A cut-down id names its client only when one client's id has those low bits. A booster that has run out is dropped
-- either way, and so is one that still runs but can't be traced, because nothing could load it for its owner anyway.
WITH lost AS (
    DELETE FROM progression_boosters AS b
    WHERE NOT EXISTS (SELECT 1 FROM clients AS c WHERE c.id = b.client)
    RETURNING b.client, b.expiry),
     owner AS (
         SELECT min(c.id) AS client, lost.expiry
         FROM lost
                  JOIN clients AS c ON c.id::BIT(32)::INTEGER = lost.client
         WHERE lost.expiry > (extract(EPOCH FROM clock_timestamp()) * 1000)::BIGINT
         GROUP BY lost.client, lost.expiry
         HAVING count(*) = 1)
INSERT INTO progression_boosters (client, expiry)
SELECT client, expiry
FROM owner
ON CONFLICT (client) DO UPDATE SET expiry = greatest(progression_boosters.expiry, excluded.expiry);

ALTER TABLE progression_boosters
    ADD CONSTRAINT progression_boosters_client_fkey FOREIGN KEY (client) REFERENCES clients (id) ON DELETE CASCADE;
