package me.mykindos.betterpvp.clans.world.ship.crew;

import lombok.Value;
import me.mykindos.betterpvp.clans.world.sailing.MapPlace;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import org.bukkit.entity.Player;

/** A crew getting ready to leave, as one player sees it. */
@Value
public class WaitingCrew {

    Crew crew;
    Player captain;
    MapPlace destination;
    /** Whether the captain is a clanmate, and otherwise an ally. */
    boolean clanmate;
    /** Whether clouds still cover the destination for the player, who can't sail there then. */
    boolean clouded;

    public boolean isJoinable() {
        return !clouded && !crew.isFull();
    }
}
