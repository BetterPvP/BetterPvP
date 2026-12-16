package me.mykindos.betterpvp.core.item.component.impl.duplication;

import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.ItemComponent;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Marks an item that no duplication recipe, such as the Mirror of Kalandra, may copy. Items opt in by declaring it on
 * their {@link me.mykindos.betterpvp.core.item.BaseItem} via {@code addBaseComponent(...)}, so a plugin can protect
 * its own items without core knowing about them.
 * <p>
 * It belongs to the item itself, not to what the item holds: a weapon with a non-duplicable item socketed in it stays
 * duplicable, sockets included. Like other base components it is never written to the item's persistent data.
 */
public final class NotDuplicableComponent implements ItemComponent {

    public static final NamespacedKey KEY = new NamespacedKey("core", "not_duplicable");

    /** The shared instance; the component carries no state. */
    public static final NotDuplicableComponent INSTANCE = new NotDuplicableComponent();

    private NotDuplicableComponent() {
    }

    /**
     * Whether a duplication recipe may copy {@code item}.
     *
     * @param item the item to copy
     * @return false if the item is marked not duplicable
     */
    public static boolean isDuplicable(@NotNull ItemInstance item) {
        return item.getComponent(NotDuplicableComponent.class).isEmpty();
    }

    /**
     * Why a duplication recipe refuses {@code item}, as a message for the player.
     *
     * @param item the item to copy
     * @return a localised reason naming the item, or null if it may be duplicated
     */
    public static @Nullable Component refusal(@NotNull ItemInstance item) {
        if (isDuplicable(item)) {
            return null;
        }
        return Translations.component("core.item.duplication.refused", item.getView().getName());
    }

    @Override
    public @NotNull NamespacedKey getNamespacedKey() {
        return KEY;
    }

    @Override
    public ItemComponent copy() {
        return INSTANCE;
    }

    @Override
    public String toString() {
        return "NotDuplicableComponent";
    }
}
