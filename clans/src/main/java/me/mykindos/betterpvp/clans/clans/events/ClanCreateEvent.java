package me.mykindos.betterpvp.clans.clans.events;

import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.core.components.clans.events.ClanEvent;
import org.bukkit.entity.Player;

import java.util.concurrent.CompletableFuture;

/**
 * Asks for a clan to be created. The clan exists only once {@link #whenCreated()} answers true, because the Clans
 * service may refuse a name another server took first.
 */
@EqualsAndHashCode(callSuper = true)
public class ClanCreateEvent extends ClanEvent<Clan> {

    @EqualsAndHashCode.Exclude
    private final CompletableFuture<Boolean> created = new CompletableFuture<>();

    public ClanCreateEvent(Player player, Clan clan) {
        super(player, clan);
    }

    /** Completes on the main thread with whether the clan was created. */
    public CompletableFuture<Boolean> whenCreated() {
        return created;
    }

    public void settle(boolean applied) {
        created.complete(applied);
    }

}

