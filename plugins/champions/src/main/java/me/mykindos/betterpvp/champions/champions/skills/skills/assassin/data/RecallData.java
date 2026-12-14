package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.data;

import lombok.Getter;
import org.bukkit.Location;

import java.util.LinkedList;

/**
 * Where a Recall user has been lately, newest first.
 */
public class RecallData {

    @Getter
    private final LinkedList<Location> markers = new LinkedList<>();

    /**
     * Adds where the player is now, dropping the oldest marker past {@code maxMarkers}.
     */
    public void push(Location location, double maxMarkers) {
        markers.addFirst(location);
        if (markers.size() > maxMarkers) {
            markers.removeLast();
        }
    }

}
