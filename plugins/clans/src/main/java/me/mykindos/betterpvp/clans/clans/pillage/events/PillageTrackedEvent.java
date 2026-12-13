package me.mykindos.betterpvp.clans.clans.pillage.events;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.pillage.PillageHandler;
import me.mykindos.betterpvp.core.framework.events.CustomEvent;

/**
 * This server began tracking a pillage, whether it started it, another server did, or it was running before this
 * server started. Fired once per server for each pillage, so it suits what every server shows or arms. What happens
 * once across the network, such as the spoils, listens to {@link PillageStartEvent} instead.
 *
 * @see PillageHandler#startPillage(Pillage)
 */
@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
public class PillageTrackedEvent extends CustomEvent {

    private final Pillage pillage;

}
