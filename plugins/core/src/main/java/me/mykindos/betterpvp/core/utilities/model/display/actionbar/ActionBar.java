package me.mykindos.betterpvp.core.utilities.model.display.actionbar;

import lombok.extern.slf4j.Slf4j;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.data.PriorityData;
import me.mykindos.betterpvp.core.utilities.model.data.PriorityDataBlockingQueue;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import me.mykindos.betterpvp.core.utilities.model.display.IDisplayQueue;
import me.mykindos.betterpvp.core.utilities.model.display.component.TimedComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import org.apache.commons.lang3.tuple.Pair;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

@Slf4j
public class ActionBar implements IDisplayQueue<DisplayObject<Component>> {

    protected static final Component EMPTY = Component.empty();

    /** The client starts to fade an action bar out 2 seconds after it got it, so an unchanged one is sent again before that. */
    private static final long RESEND_MILLIS = 1000;

    /** Queued components draw this shadow unless they set their own. */
    protected static final ShadowColor SHADOW = ShadowColor.shadowColor(0xFF000000);

    /**
     * These components are sent to the player for a set amount of seconds, in order of priority, and are removed after being shown.
     * <p>
     * These take priority over static components.
     * Higher priority components are shown first.
     */
    protected final PriorityDataBlockingQueue<DisplayObject<Component>> components = new PriorityDataBlockingQueue<>(20);

    // Use a lock to synchronize access to the components PriorityQueue
    protected final Object lock = new Object();

    /** The last component sent, the language it was drawn in and the entity id, which is new each time a player joins. */
    private List<Object> sent;
    private long sentAt;

    @Override
    public void add(int priority, DisplayObject<Component> component) {
        synchronized (lock) {
            components.put(priority, component);
            if (component instanceof TimedComponent timed && !timed.isWaitToExpire()) {
                timed.startTime();
            }
        }
    }

    @Override
    public void remove(DisplayObject<Component> component) {
        synchronized (lock) {
            components.removeIf(pair -> pair.getRight().equals(component));
        }
    }

    @Override
    public void clear() {
        synchronized (lock) {
            components.clear();
        }
    }

    @Override
    public boolean hasElementsQueued() {
        synchronized (lock) {
            return !components.isEmpty();
        }
    }

    @Override
    public void show(Gamer gamer) {
        // Cleanup the action bar
        cleanUp();

        // The component to show
        Component component;
        synchronized (lock) {
            component = hasElementsQueued() ?  nextComponent(gamer) : EMPTY;
        }
        if (component == null) {
            component = EMPTY;
        }

        final Player player = Bukkit.getPlayer(UUID.fromString(gamer.getUuid()));
        if (player != null) {
            send(player, component);
        }
    }

    /**
     * Sends the component if it isn't what the player already sees. Any translatable nodes (e.g. cooldown ability names)
     * are resolved into their locale server-side, so they never display as raw keys.
     */
    protected final void send(Player player, Component component) {
        final List<Object> next = List.of(component, player.locale(), player.getEntityId());
        final long now = System.currentTimeMillis();
        if (next.equals(sent) && now - sentAt < RESEND_MILLIS) {
            return;
        }
        sent = next;
        sentAt = now;
        player.sendActionBar(Translations.render(component, player.locale()));
    }

    protected Component nextComponent(Gamer gamer) {
        synchronized (lock) {
            // The head of the queue comes first, the rest in no particular order. Each provider is asked once,
            // since one that depends on time or on the held item can have nothing to show when asked again.
            for (Pair<PriorityData, DisplayObject<Component>> pair : components) {
                final DisplayObject<Component> display = pair.getRight();
                final Component component = display.getProvider().apply(gamer);
                if (component == null) {
                    continue;
                }

                if (display instanceof TimedComponent timed) {
                    timed.startTime();
                }
                return component.shadowColorIfAbsent(SHADOW);
            }
            return EMPTY;
        }
    }

    public void cleanUp() {
        synchronized (lock) {
            // Clean up dynamic components that have expired
            components.removeIf(pair -> pair.getRight().isInvalid());
        }
    }
}