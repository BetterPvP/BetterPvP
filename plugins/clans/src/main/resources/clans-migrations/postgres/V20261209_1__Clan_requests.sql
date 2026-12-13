-- The Clans service's answer to each mutation it applied, by the id the asking server gave it. A server that heard no
-- answer asks again with the same id, and gets this answer instead of the mutation applied twice.
CREATE TABLE IF NOT EXISTS clan_requests
(
    id         VARCHAR(64) PRIMARY KEY,
    sequence   BIGINT      NOT NULL,
    value      TEXT        NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS clan_requests_created_at ON clan_requests (created_at);
