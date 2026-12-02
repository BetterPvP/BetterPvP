-- The number of the last clan change the Clans service applied. It is raised in the same transaction as the change,
-- so it carries on across service restarts and a refused change never takes a number. Servers compare it with the
-- last announcement they heard to notice one they missed.
CREATE TABLE IF NOT EXISTS clan_change_sequence
(
    id       SMALLINT PRIMARY KEY,
    sequence BIGINT   NOT NULL
);
