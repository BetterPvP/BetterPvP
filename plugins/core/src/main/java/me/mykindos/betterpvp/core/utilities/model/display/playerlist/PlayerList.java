package me.mykindos.betterpvp.core.utilities.model.display.playerlist;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import me.mykindos.betterpvp.core.utilities.model.display.component.TimedComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class PlayerList {

    static final Component EMPTY = Component.empty();

    private final List<DisplayObject<Component>> headers = new ArrayList<>();
    private final List<DisplayObject<Component>> footers = new ArrayList<>();

    // Use a lock to synchronize access to the components PriorityQueue
    private final Object lock = new Object();

    /** The last header and footer sent, their language and the entity id, which is new each time a player joins. */
    private List<Object> sent;

    public List<DisplayObject<Component>> getHeader() {
        synchronized (lock) {
            return headers;
        }
    }

    public List<DisplayObject<Component>> getFooter() {
        synchronized (lock) {
            return footers;
        }
    }

    public void add(PlayerListType type, DisplayObject<Component> component) {
        synchronized (lock) {
            List<DisplayObject<Component>> components = type == PlayerListType.HEADER ? headers : footers;
            components.add(component);
            if (component instanceof TimedComponent timed && !timed.isWaitToExpire()) {
                timed.startTime();
            }
        }
    }

    public void remove(PlayerListType type, DisplayObject<Component> component) {
        synchronized (lock) {
            List<DisplayObject<Component>> components = type == PlayerListType.HEADER ? headers : footers;
            components.remove(component);
        }
    }

    public void clear() {
        synchronized (lock) {
            headers.clear();
            footers.clear();
        }
    }

    public void show(Gamer gamer) {
        // Cleanup the action bar
        cleanUp();

        // The component to show
        Component header;
        Component footer;
        synchronized (lock) {
            header = getComponent(PlayerListType.HEADER, gamer);
            footer = getComponent(PlayerListType.FOOTER, gamer);
        }

        // Send the tab list to the player if it changed, resolving any translatable header/footer into their locale.
        final Player player = Bukkit.getPlayer(UUID.fromString(gamer.getUuid()));
        if (player != null) {
            final Locale locale = player.locale();
            final List<Object> next = List.of(header, footer, locale, player.getEntityId());
            if (next.equals(sent)) {
                return;
            }
            sent = next;
            player.sendPlayerListHeaderAndFooter(Translations.render(header, locale), Translations.render(footer, locale));
        }
    }

    private Component getComponent(PlayerListType type, Gamer gamer) {
        synchronized (lock) {
            List<DisplayObject<Component>> components = type == PlayerListType.HEADER ? headers : footers;
            if (components.isEmpty()) {
                return EMPTY;
            }

            final Iterator<DisplayObject<Component>> iterator = components.iterator();
            Component advComponent = null;

            do {
                DisplayObject<Component> display = iterator.next();
                Component provided = display.getProvider().apply(gamer);
                if (provided != null) {
                    if (advComponent == null) {
                        advComponent = provided;
                    } else {
                        advComponent = advComponent.appendNewline().append(provided);
                    }

                    if (display instanceof TimedComponent timed) {
                        timed.startTime();
                    }
                }
            } while (iterator.hasNext());

            return advComponent == null ? EMPTY : advComponent;
        }
    }

    private void cleanUp() {
        synchronized (lock) {
            // Clean up dynamic components that have expired
            headers.removeIf(DisplayObject::isInvalid);
            footers.removeIf(DisplayObject::isInvalid);
        }
    }
}