-- Pillages that are running, so every server knows of them and a restart does not end them. The Clans service writes
-- a row when a pillage starts, in the same transaction that ends the two clans' enmity. A row whose finish_at has
-- passed is over and is cleared by the next pillage.
CREATE TABLE IF NOT EXISTS clan_pillages
(
    pillager   BIGINT NOT NULL REFERENCES clans (id) ON DELETE CASCADE,
    pillaged   BIGINT NOT NULL REFERENCES clans (id) ON DELETE CASCADE,
    started_at BIGINT NOT NULL,
    finish_at  BIGINT NOT NULL,
    PRIMARY KEY (pillager, pillaged)
);
