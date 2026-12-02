package me.mykindos.betterpvp.core.cooldowns;

import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a cooldown is called on screen, and which item a cooldown's action bar belongs to.
 */
final class CooldownLabels {

    /**
     * Maps a cooldown name (the stable internal identifier, e.g. {@code "Blink"} or {@code "Wind Slash"}) to a
     * (translatable) display component, so cooldowns shown on the action bar and in chat use the localized
     * skill/ability display name rather than the raw English identifier. Populated centrally when skills load
     * ({@code ChampionsSkillManager}) and when displayed interactions trigger ({@code CooldownInteraction}).
     */
    private static final Map<String, ComponentLike> DISPLAY_NAMES = new ConcurrentHashMap<>();

    private final ItemFactory itemFactory;

    CooldownLabels(@NotNull ItemFactory itemFactory) {
        this.itemFactory = itemFactory;
    }

    void registerDisplayName(@NotNull String cooldownName, @NotNull ComponentLike displayName) {
        DISPLAY_NAMES.put(cooldownName, displayName);
    }

    /**
     * Resolves the display component for a cooldown identifier. Resolution order:
     * <ol>
     *   <li>if the cooldown name is itself a translation key, render it as a translatable (preferred: pass
     *       a {@code <module>.<...>.name} key as the cooldown name and it localizes per-viewer)</li>
     *   <li>otherwise a {@link #registerDisplayName registered} display component, if any</li>
     *   <li>otherwise the raw name as literal text.</li>
     * </ol>
     * The returned component carries no colour or decoration of its own, so the caller styles it.
     */
    static Component displayName(String cooldownName) {
        if (Translations.hasTranslation(cooldownName)) {
            return Translations.component(cooldownName);
        }
        final ComponentLike display = DISPLAY_NAMES.get(cooldownName);
        return display != null ? display.asComponent() : Component.text(cooldownName);
    }

    /**
     * The base item behind whatever the player holds in their main hand.
     *
     * @throws IllegalArgumentException when the hand is empty or holds no custom item
     */
    @NotNull BaseItem heldBaseItem(@NotNull Player player) {
        final ItemStack itemInMainHand = player.getEquipment().getItemInMainHand();
        if (itemInMainHand.getType().isAir()) {
            throw new IllegalArgumentException("Cannot use ability with no held item");
        }
        return itemFactory.fromItemStack(itemInMainHand)
                .map(ItemInstance::getBaseItem)
                .orElseThrow(() -> new IllegalArgumentException("Cannot use ability with no held item"));
    }

    boolean isHolding(@NotNull Player player, @NotNull BaseItem item) {
        return itemFactory.fromItemStack(player.getEquipment().getItemInMainHand())
                .map(instance -> instance.getBaseItem() == item)
                .orElse(false);
    }

    @Nullable String resolveItemKey(@NotNull BaseItem item) {
        final NamespacedKey key = itemFactory.getItemRegistry().getKey(item);
        return key == null ? null : key.toString();
    }

    /**
     * Cheap PDC string compare instead of {@link ItemFactory#fromItemStack(ItemStack)}, since this runs every
     * action-bar frame for every online player and rebuilding an {@link ItemInstance} each time is too costly.
     */
    boolean isHoldingItemWithKey(@NotNull Player player, @NotNull String expectedItemKey) {
        final ItemStack item = player.getEquipment().getItemInMainHand();
        if (item.getType().isAir()) return false;
        final ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        final String heldKey = meta.getPersistentDataContainer()
                .get(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING);
        return expectedItemKey.equals(heldKey);
    }
}
