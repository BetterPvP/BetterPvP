package me.mykindos.betterpvp.core.framework.display;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.WeakHashMap;

@Singleton
public class DisplayEditorManager implements Listener {

    private static final Object DUMMY = new Object();

    private static Component quaternion(Component label, Quaternionf quaternion) {
        return Translations.component("core.display.quaternion",
                label.color(NamedTextColor.GREEN),
                Component.text(String.format("%.2f", quaternion.w), NamedTextColor.AQUA),
                Component.text(String.format("%.2f", quaternion.x), NamedTextColor.RED),
                Component.text(String.format("%.2f", quaternion.y), NamedTextColor.GOLD),
                Component.text(String.format("%.2f", quaternion.z), NamedTextColor.YELLOW)
        );
    }

    private static Component vector(Component label, Vector3f vector) {
        return Translations.component("core.display.vector",
                label.color(NamedTextColor.GREEN),
                Component.text(String.format("%.2f", vector.x), NamedTextColor.GRAY),
                Component.text(String.format("%.2f", vector.y), NamedTextColor.GRAY),
                Component.text(String.format("%.2f", vector.z), NamedTextColor.GRAY)
        );
    }

    private final ClientManager clientManager;

    @Inject
    DisplayEditorManager(ClientManager clientManager) {
        this.clientManager = clientManager;
    }

    private final WeakHashMap<Player, Display> selectedDisplays = new WeakHashMap<>();
    private final LoadingCache<Player, Object> selecting = Caffeine.newBuilder()
            .weakKeys()
            .expireAfterWrite(15, java.util.concurrent.TimeUnit.SECONDS)
            .build(player -> DUMMY);

    private final PermanentComponent actionBar = new PermanentComponent(gmr -> {
        final Display display = selectedDisplays.get(gmr.getPlayer());
        final Transformation t = display.getTransformation();
        final Component translation = vector(Translations.component("core.display.label.translation"), t.getTranslation());
        final Component left = quaternion(Translations.component("core.display.label.left"), t.getLeftRotation());
        final Component scale = vector(Translations.component("core.display.label.scale"), t.getScale());
        final Component right = quaternion(Translations.component("core.display.label.right"), t.getRightRotation());
        return translation.appendSpace().append(left).appendSpace().append(scale).appendSpace().append(right);
    });

    /**
     * Get the selected display for a player
     * @param player The player
     * @param display The display
     * @return True if the display was selected or there was a display to deselect, false otherwise
     */
    public boolean selectDisplay(@NotNull Player player, @Nullable Display display) {
        final Display previous = selectedDisplays.remove(player);
        if (previous != null) {
            UtilPlayer.setGlowing(player, previous, false);
        }

        final Gamer gamer = clientManager.search().online(player).getGamer();
        if (display == null) {
            gamer.getActionBar().remove(actionBar);
            return previous != null;
        }

        selectedDisplays.put(player, display);
        display.setGlowColorOverride(Color.GREEN);
        UtilPlayer.setGlowing(player, display, true);
        gamer.getActionBar().add(50, actionBar);
        return true;
    }

    public Display getSelectedDisplay(Player player) {
        return selectedDisplays.get(player);
    }

    public void startSelecting(@NotNull Player player) {
        // refresh() loads on the common pool, so a swing straight after could miss the entry
        selecting.put(player, DUMMY);
    }

    @EventHandler
    public void onInteract(PlayerArmSwingEvent event) {
        if (!selecting.asMap().containsKey(event.getPlayer())) {
            return;
        }

        final Vector direction = event.getPlayer().getLocation().getDirection();
        final Collection<Display> displays = event.getPlayer().getWorld().getEntitiesByClass(Display.class);
        Entity result = null;
        for (double i = 0; i < 3; i += 0.25) {
            final Location location = event.getPlayer().getEyeLocation().add(direction.clone().multiply(i));
            for (Display display : displays) {
                if (display.getLocation().distanceSquared(location) <= 1) {
                    result = display;
                    break;
                }
            }
        }

        if (!(result instanceof Display display)) {
            return;
        }

        selectDisplay(event.getPlayer(), display);
        selecting.invalidate(event.getPlayer());
        UtilMessage.message(event.getPlayer(), "core.prefix.display", "core.display.selected");
    }

}
