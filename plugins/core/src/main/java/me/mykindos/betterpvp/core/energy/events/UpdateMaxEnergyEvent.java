package me.mykindos.betterpvp.core.energy.events;

import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.core.framework.events.CustomCancellableEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

@Getter
@Setter
public class UpdateMaxEnergyEvent extends CustomCancellableEvent {
    private final Player player;
    private double newMax;

    public UpdateMaxEnergyEvent(Player player, double newMax) {
        // Asked for on whatever thread first reads a player's energy, and Paper refuses an async event on the main thread
        super(!Bukkit.isPrimaryThread());
        this.player = player;
        this.newMax = newMax;
    }
}
