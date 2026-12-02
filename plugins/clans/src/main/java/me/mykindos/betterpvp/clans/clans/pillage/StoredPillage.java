package me.mykindos.betterpvp.clans.clans.pillage;

import lombok.Value;

/** A running pillage as Postgres holds it, by clan id. */
@Value
public class StoredPillage {
    long pillager;
    long pillaged;
    long startedAt;
    long finishAt;
}
