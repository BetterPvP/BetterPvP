package me.mykindos.betterpvp.clans.clans.pillage.events;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.core.framework.events.CustomEvent;

/**
 * This server began tracking a pillage it did not start here: one another server started, or one that was running
 * before this server started. Only what a pillage needs on every server runs again, never its spoils.
 */
@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
public class PillageAdoptEvent extends CustomEvent {

    private final Pillage pillage;

}
