package me.mykindos.betterpvp.game.framework.match;

import org.bukkit.event.Listener;

import java.util.Set;

/**
 * The objects of one match of a game. Each game type has a subcomponent that extends this.
 */
public interface Match {

    /**
     * Registered while the match is in game, and unregistered when it leaves that state.
     */
    Set<Listener> listeners();

}
