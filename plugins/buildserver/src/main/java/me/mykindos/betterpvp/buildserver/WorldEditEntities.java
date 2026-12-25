package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

/** Makes WorldEdit copy entities as well, which it only does with a flag. Placed models are entities. */
@Singleton
class WorldEditEntities implements Listener {

    private static final Pattern COPIES = Pattern.compile("(/(?:worldedit:|fastasyncworldedit:)?/(?:copy|cp|cut|paste|pa?|place|move|mv|stack))(?= |$)(.*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern FLAG = Pattern.compile("(^| )-[a-z]*e[a-z]*( |$)");

    @Inject
    WorldEditEntities() {
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        final Matcher command = COPIES.matcher(event.getMessage());
        if (command.matches() && !FLAG.matcher(command.group(2)).find()) {
            event.setMessage(command.group(1) + " -e" + command.group(2));
        }
    }
}
