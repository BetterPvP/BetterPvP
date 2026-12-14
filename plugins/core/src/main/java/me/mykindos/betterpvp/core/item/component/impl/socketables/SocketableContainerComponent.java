package me.mykindos.betterpvp.core.item.component.impl.socketables;

import com.google.common.base.Preconditions;
import lombok.Getter;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.ItemComponent;
import me.mykindos.betterpvp.core.item.component.LoreComponent;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Container component that holds multiple runes for an item.
 * Defines the current available sockets and maximum upgradeable socket capacity.
 * <ul>
 *     <li>sockets: Current number of rune slots available</li>
 *     <li>maxSockets: Maximum number of sockets this item can be upgraded to</li>
 * </ul>
 */
@Getter
public class SocketableContainerComponent implements ItemComponent, LoreComponent {

    private static final NamespacedKey COMPONENT_KEY = new NamespacedKey("core", "rune-container");

    private final int sockets;
    private final int maxSockets;
    private final List<Socketable> socketables;
    /**
     * Saved rune keys that are not in this server's rune registry. They take sockets and are saved back unchanged.
     */
    private final List<NamespacedKey> unknownRunes;

    /**
     * Creates a new rune container with no rune sockets.
     */
    public SocketableContainerComponent() {
        this(0, 0, new ArrayList<>());
    }

    /**
     * Creates a new rune container with the specified number of sockets.
     * For backwards compatibility, sets maxSockets equal to sockets.
     *
     * @param sockets Maximum number of runes this item can hold
     */
    public SocketableContainerComponent(int sockets) {
        this(sockets, sockets, new ArrayList<>());
    }

    /**
     * Creates a new rune container with the specified sockets and runes.
     * For backwards compatibility, sets maxSockets equal to sockets.
     *
     * @param sockets Maximum number of runes this item can hold
     * @param socketables List of runes currently applied to the item
     */
    public SocketableContainerComponent(int sockets, List<Socketable> socketables) {
        this(sockets, sockets, socketables);
    }

    /**
     * Creates a new rune container with specified sockets and max capacity.
     *
     * @param sockets Current number of available rune slots
     * @param maxSockets Maximum number of sockets this item can be upgraded to
     */
    public SocketableContainerComponent(int sockets, int maxSockets) {
        this(sockets, maxSockets, new ArrayList<>());
    }

    /**
     * Creates a new rune container with specified sockets, max capacity, and runes.
     *
     * @param sockets Current number of available rune slots
     * @param maxSockets Maximum number of sockets this item can be upgraded to
     * @param socketables List of runes currently applied to the item
     * @throws IllegalArgumentException if maxSockets is less than sockets
     */
    public SocketableContainerComponent(int sockets, int maxSockets, List<Socketable> socketables) {
        this(sockets, maxSockets, socketables, List.of());
    }

    /**
     * Creates a rune container that also keeps runes this server does not know.
     *
     * @param unknownRunes Saved rune keys that are not in the rune registry
     * @throws IllegalArgumentException if maxSockets is less than sockets
     */
    public SocketableContainerComponent(int sockets, int maxSockets, List<Socketable> socketables,
                                        List<NamespacedKey> unknownRunes) {
        if (maxSockets < sockets) {
            throw new IllegalArgumentException(
                "maxSockets (" + maxSockets + ") cannot be less than sockets (" + sockets + ")"
            );
        }
        this.sockets = sockets;
        this.maxSockets = maxSockets;
        this.socketables = new ArrayList<>(socketables);
        this.unknownRunes = List.copyOf(unknownRunes);
    }
    
    /**
     * Gets an unmodifiable view of the runes in this container
     * 
     * @return List of runes
     */
    public List<Socketable> getSocketables() {
        return Collections.unmodifiableList(socketables);
    }
    
    /**
     * Gets the number of available sockets in this container
     * 
     * @return Number of available sockets
     */
    public int getAvailablesockets() {
        return sockets - socketables.size() - unknownRunes.size();
    }

    /**
     * Checks if this container has a specific rune
     * @param socketable The rune to check for
     * @return true if the rune is present in this container
     */
    public boolean hasRune(@NotNull Socketable socketable) {
        return socketables.contains(socketable);
    }
    
    /**
     * Checks if this container has any available sockets
     * 
     * @return true if there are available sockets
     */
    public boolean hasAvailableSockets() {
        return getAvailablesockets() > 0;
    }

    @Override
    public boolean isCompatibleWith(@NotNull Item item) {
        return socketables.stream().allMatch(rune -> rune.canApply(item));
    }

    @Override
    public @NotNull NamespacedKey getNamespacedKey() {
        return COMPONENT_KEY;
    }

    @Override
    public @NotNull ItemComponent copy() {
        return new SocketableContainerComponent(sockets, maxSockets, List.copyOf(socketables), unknownRunes);
    }

    /**
     * Counts the copies of a socketable in this container. Only socketables that
     * {@link Socketable#allowsDuplicates() allow duplicates} can have more than one.
     *
     * @param socketable The socketable to count
     * @return How many sockets it fills
     */
    public int count(@NotNull Socketable socketable) {
        return (int) socketables.stream().filter(socketable::equals).count();
    }

    @Override
    public List<Component> getLines(ItemInstance item) {
        Preconditions.checkState(socketables.size() <= sockets, "Too many runes on item");

        final List<Component> loreLines = new ArrayList<>();

        // Copies of the same socketable share one entry, counted, in the order they were first socketed
        final Map<Socketable, Integer> groups = new LinkedHashMap<>();
        for (Socketable socketable : socketables) {
            groups.merge(socketable, 1, Integer::sum);
        }

        // Unknown runes take their sockets without a line of their own
        final int unused = Math.max(0, getAvailablesockets());
        int remaining = groups.size();
        for (Map.Entry<Socketable, Integer> group : groups.entrySet()) {
            final Socketable socketable = group.getKey();
            Component name = socketable.getSocketedName()
                    .color(socketable.getSocketColor())
                    .decorate(TextDecoration.UNDERLINED);
            Component line = Component.text("[", NamedTextColor.GRAY)
                    .append(Component.text("✔", NamedTextColor.GREEN))
                    .append(Component.text("]", NamedTextColor.GRAY))
                    .appendSpace()
                    .append(name);
            if (group.getValue() > 1) {
                line = line.append(Component.text(" ×" + group.getValue(), NamedTextColor.WHITE));
            }
            loreLines.add(line);
            loreLines.addAll(socketable.getDescriptionLines(group.getValue()));

            remaining--;
            if (remaining > 0 || unused > 0) {
                loreLines.add(Component.empty());
            }
        }

        for (int i = 0; i < unused; i++) {
            loreLines.add(Component.text("[", NamedTextColor.GRAY)
                    .append(Component.text("✘", NamedTextColor.RED))
                    .append(Component.text("]", NamedTextColor.GRAY))
                    .appendSpace()
                    .append(Translations.component("core.socketable.empty-socket").color(NamedTextColor.GRAY)));
        }
        return loreLines;
    }

    @Override
    public int getRenderPriority() {
        return 2;
    }

    @Override
    public int getLorePage() {
        return 1;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;

        SocketableContainerComponent that = (SocketableContainerComponent) o;
        return sockets == that.sockets
            && maxSockets == that.maxSockets
            && Objects.equals(socketables, that.socketables);
    }

    @Override
    public int hashCode() {
        int result = Integer.hashCode(sockets);
        result = 31 * result + Integer.hashCode(maxSockets);
        result = 31 * result + (socketables != null ? socketables.stream().mapToInt(Socketable::hashCode).sum() : 0);
        return result;
    }
}