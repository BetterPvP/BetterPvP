-- flyway:executeInTransaction=false
-- Clients are looked up by name ignoring case. Production already has this index, made by hand under this name,
-- so it is adopted there as it is.
CREATE INDEX CONCURRENTLY IF NOT EXISTS clients_name_lower_index ON clients (lower(name));
