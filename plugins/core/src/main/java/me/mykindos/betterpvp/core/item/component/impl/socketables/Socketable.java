package me.mykindos.betterpvp.core.item.component.impl.socketables;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;
import me.mykindos.betterpvp.core.item.component.impl.stat.ItemStat;
import me.mykindos.betterpvp.core.utilities.ComponentWrapper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static me.mykindos.betterpvp.core.utilities.UtilMessage.miniMessage;

/**
 * Represents a rune that can be applied to items.
 * Runes are special enhancements that can modify the properties of items.
 *
 * @see RuneItem
 */
public interface Socketable {

    static boolean isDamageable(@NotNull Item item) {
        final ItemStack itemStack;
        if (item instanceof ItemInstance itemInstance) {
            itemStack = itemInstance.createItemStack();
        } else if (item instanceof BaseItem baseItem) {
            itemStack = baseItem.getModel();
        } else {
            throw new IllegalArgumentException("Item must be an ItemInstance or BaseItem");
        }
        return itemStack.hasItemMeta() && itemStack.getItemMeta() instanceof Damageable;
    }

    /**
     * Gets the namespaced key that is used when this rune is applied to an item.
     *
     * @return The namespaced key
     */
    @NotNull NamespacedKey getKey();

    /**
     * Gets the name of this rune.
     *
     * <p>This is a stable identity string used for modifiers, logging and lookups; it is NOT localized.
     * For the localized display name shown in item name/lore, use {@link #getDisplayName()}.</p>
     *
     * @return The name of the rune
     */
    @NotNull String getName();

    /**
     * Gets the localized display name component of this rune, rendered per viewer at the packet boundary.
     *
     * <p>Defaults to a plain text component wrapping {@link #getName()}. Translatable runes override this to
     * return a {@code Translations.component("core.item.rune.<name>.name")} translatable component.</p>
     *
     * @return The display name component of the rune
     */
    default @NotNull Component getDisplayName() {
        return Component.text(getName());
    }

    /**
     * Gets the description of this rune.
     *
     * @return The description of the rune
     */
    @NotNull String getDescription();

    /**
     * Gets the localized, line-wrapped description of this rune, rendered per viewer at the packet boundary.
     *
     * <p>Defaults to deserializing {@link #getDescription()} (with its inline MiniMessage tags) under a gray
     * base colour. Translatable runes override this to return tag-free, translatable lines via
     * {@code Translations.componentLines("core.item.rune.<name>.lore", styledArgs...)}.</p>
     *
     * @return The description lines of the rune
     */
    default @NotNull List<Component> getDescriptionLines() {
        return ComponentWrapper.wrapLine(miniMessage.deserialize("<gray>" + getDescription()));
    }

    /**
     * The lines shown on the item this socketable comes as, such as a rune or an Augment Crystal, above the list of
     * items it fits. Defaults to {@link #getDescriptionLines()}; a socketable that has more to say about itself before
     * it is socketed, such as an augment's kind, tiers and targets, overrides this.
     *
     * @return The lines of the socketable's own item
     */
    default @NotNull List<Component> getItemDescriptionLines() {
        return getDescriptionLines();
    }

    /**
     * Gets the description of {@code count} copies of this socketable, socketed on one item. An item's socket lore
     * shows copies as one entry, so a socketable whose copies stack shows their combined effect here.
     *
     * <p>Defaults to {@link #getDescriptionLines()}, which is right for socketables that don't
     * {@link #allowsDuplicates() allow duplicates} and for those whose copies don't stack.</p>
     *
     * @param count how many copies the item holds, at least 1
     * @return The description lines of that many copies
     */
    default @NotNull List<Component> getDescriptionLines(int count) {
        return getDescriptionLines();
    }

    /**
     * Whether an item may hold more than one copy of this socketable. Runes and gems are unique on an item, so this
     * is false by default. Skill augments allow duplicates.
     *
     * @return true if an item may hold several copies of this socketable
     */
    default boolean allowsDuplicates() {
        return false;
    }

    /**
     * Why this socketable can't join an item that already holds {@code socketed}, beyond the checks every socketable
     * gets (a matching group, a free socket and duplicates). Skill augments use it to refuse a second behaviour
     * override on one item.
     *
     * @param socketed the socketables the item already holds, in socket order
     * @return a localised reason to show the player, or null if this socketable may join them
     */
    default @Nullable Component getSocketRefusal(@NotNull List<Socketable> socketed) {
        return null;
    }

    /**
     * Why this socketable can't be socketed into anything, whatever the item, such as a skill augment whose behaviour
     * isn't in the game yet. The pedestal refuses it as soon as it is placed, even with no item to socket it into.
     *
     * @return a localised reason to show the player, or null if some item may take this socketable
     */
    default @Nullable Component getStandaloneRefusal() {
        return null;
    }

    /**
     * Why this socketable can't join {@code target}, an item it otherwise fits, that already holds {@code socketed}.
     * Skill augments use it to refuse an item none of whose skills they could change. Defaults to
     * {@link #getSocketRefusal(List)}, which doesn't need the item.
     *
     * @param target   the item it would join
     * @param socketed the socketables the item already holds, in socket order
     * @return a localised reason to show the player, or null if this socketable may join it
     */
    default @Nullable Component getSocketRefusal(@NotNull Item target, @NotNull List<Socketable> socketed) {
        return getSocketRefusal(socketed);
    }

    /**
     * Lines shown to the player before they confirm socketing this, and in its imbuement recipes. Empty for no
     * warning, which means the pedestal sockets it on the first right-click.
     *
     * @return localised warning lines, such as that the socketable is used up and can't be removed
     */
    default @NotNull List<Component> getSocketWarning() {
        return Collections.emptyList();
    }

    /**
     * The name shown for this socketable in an item's socket lore, rendered per viewer at the packet boundary.
     *
     * <p>Defaults to {@link #getDisplayName()}. A socketable whose display name describes the item it comes as (such
     * as an Augment Crystal) overrides this with the name of the effect alone.</p>
     *
     * @return The name shown in a filled socket
     */
    default @NotNull Component getSocketedName() {
        return getDisplayName();
    }

    /**
     * The colour of this socketable's name in an item's socket lore. Runes and gems are green; augments use their
     * rarity colour so the two are easy to tell apart.
     *
     * @return The colour of the socketed name
     */
    default @NotNull TextColor getSocketColor() {
        return NamedTextColor.GREEN;
    }

    /**
     * Gets the groups that this rune belongs to.
     * @return An array of rune groups that this rune belongs to
     */
    @NotNull Collection<@NotNull SocketableGroup> getGroups();

    /**
     * Gets the stats provided by this socketable.
     *
     * @return A collection of stats provided by this socketable
     */
    default @NotNull Collection<ItemStat<?>> getStats() {
        return Collections.emptyList();
    }

    /**
     * Checks if this rune can be applied to the specified item.
     *
     * @param item The item instance to check
     * @return true if the rune can be applied
     */
    default boolean canApply(@NotNull Item item) {
        return getGroups().stream().anyMatch(group -> group.canApply(item));
    }

}
