package me.mykindos.betterpvp.core.scene.behavior;

import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A label above a scene object that says something of its own to each player, in their language, or nothing at all.
 * <p>
 * One display per viewer rather than one shared display, because both halves of that need it: a shared entity carries a
 * single text, which cannot be two languages at once, and hiding one entity from most of the server is a packet per
 * player anyway. Each display is spawned invisible to everybody and then shown to the one player it was written for.
 * <p>
 * What it says is re-asked on a beat rather than pushed at this behaviour, so a label reading changing state, such as
 * whether this viewer is a captain with a ship waiting, keeps up without anything having to tell it.
 *
 * @see TagBehavior for the shared, everybody-sees-it counterpart
 */
public class ViewerTagBehavior implements SceneBehavior {

    private static final int REFRESH_TICKS = 20;

    private final Plugin plugin;
    private final TagAnchor anchor;
    private final Vector offset;
    private final Function<Player, @Nullable Component> text;
    private final Consumer<TextDisplay> look;

    private final Map<UUID, Label> labels = new HashMap<>();
    private int countdown;

    /**
     * @param text what it says to a player, or null to show them nothing. Re-asked roughly once a second
     * @param look called once for each display spawned, to change how it draws
     */
    public ViewerTagBehavior(@NotNull Plugin plugin, @NotNull TagAnchor anchor, @NotNull Vector offset,
                             @NotNull Function<Player, @Nullable Component> text, @NotNull Consumer<TextDisplay> look) {
        this.plugin = plugin;
        this.anchor = anchor;
        this.offset = offset.clone();
        this.text = text;
        this.look = look;
    }

    @Override
    public void tick() {
        if (--countdown > 0) {
            return;
        }
        countdown = REFRESH_TICKS;

        final Location at = anchor.resolve();
        if (at == null) {
            stop();
            return;
        }
        at.add(offset);

        final Map<UUID, Component> wanted = new HashMap<>();
        for (Player viewer : at.getWorld().getPlayers()) {
            final Component says = text.apply(viewer);
            if (says != null) {
                wanted.put(viewer.getUniqueId(), says);
            }
        }
        labels.entrySet().removeIf(entry -> {
            if (wanted.containsKey(entry.getKey()) && !UtilEntity.isRemoved(entry.getValue().display)) {
                return false;
            }
            despawn(entry.getValue().display);
            return true;
        });
        wanted.forEach((id, says) -> {
            final Player viewer = Bukkit.getPlayer(id);
            final Label label = labels.computeIfAbsent(id, key -> new Label(spawn(viewer, at)));
            if (!says.equals(label.says)) {
                label.says = says;
                label.display.text(Translations.render(says, viewer.locale()));
            }
        });
    }

    @Override
    public void stop() {
        labels.values().forEach(label -> despawn(label.display));
        labels.clear();
    }

    /**
     * Spawns this viewer's own copy. Invisible by default and then revealed to them alone, so it is never sent to
     * anybody else — the reverse of hiding it from everyone, which would leak it to whoever logs in next.
     */
    private @NotNull TextDisplay spawn(@NotNull Player viewer, @NotNull Location at) {
        final TextDisplay display = at.getWorld().spawn(at, TextDisplay.class, spawned -> {
            spawned.setVisibleByDefault(false);
            spawned.setPersistent(false);
            spawned.setBillboard(Display.Billboard.CENTER);
            spawned.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            spawned.setShadowed(true);
            spawned.setSeeThrough(true);
            look.accept(spawned);
        });
        viewer.showEntity(plugin, display);
        return display;
    }

    private void despawn(@NotNull TextDisplay display) {
        if (!UtilEntity.isRemoved(display)) {
            display.remove();
        }
    }

    /** One viewer's display, and what it says now. */
    @RequiredArgsConstructor
    private static final class Label {
        private final TextDisplay display;
        private Component says;
    }
}
