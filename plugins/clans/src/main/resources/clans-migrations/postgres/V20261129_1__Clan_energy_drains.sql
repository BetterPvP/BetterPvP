-- The last drain period each clan's energy was drained for. Every server asks the Clans service to drain the clans
-- with nobody online, and this row is how the service drains each clan once per period however many ask.
CREATE TABLE IF NOT EXISTS clan_energy_drains
(
    clan   BIGINT PRIMARY KEY REFERENCES clans (id) ON DELETE CASCADE,
    period BIGINT NOT NULL
);
