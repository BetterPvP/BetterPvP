package me.mykindos.betterpvp.core.item;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.item.renderer.ItemLoreRenderer;
import me.mykindos.betterpvp.core.item.renderer.ItemStackRenderer;
import me.mykindos.betterpvp.core.item.renderer.LorePages;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Represents a view-only version of an {@link ItemInstance}.
 * This item will not work with the item system, but can be used to display the item in an inventory
 * or as a placeholder.
 */
@SuppressWarnings("UnstableApiUsage")
public class ItemInstanceView implements ItemProvider {

    private static final AttributeModifier DUMMY_ATTR = new AttributeModifier(NamespacedKey.minecraft("foo"),
            0,
            AttributeModifier.Operation.MULTIPLY_SCALAR_1);

    private final ItemInstance itemInstance;

    ItemInstanceView(ItemInstance itemInstance) {
        this.itemInstance = itemInstance;
    }

    /**
     * Gets the (unresolved) item display name component.
     *
     * <p>This may contain translatable nodes. Localization into a recipient's locale happens at the
     * outgoing packet boundary ({@code ItemPacketRemapper}), not here, so canonical/view stacks are never
     * baked into a single language. It is also safe to use directly in chat/hover contexts, where the
     * audience renders per-viewer on send.</p>
     */
    public Component getName() {
        return itemInstance.getBaseItem().getItemNameRenderer().createName(itemInstance);
    }

    @Override
    public @NotNull ItemStack get(@Nullable String lang) {
        return get(lang, null);
    }

    /**
     * Render this view on a specific lore page.
     *
     * @param lang the language (currently unused)
     * @param page the lore page to render, or {@code null} for the item's most relevant page
     * @return the rendered display item stack
     */
    public @NotNull ItemStack get(@Nullable String lang, @Nullable Integer page) {
        // The view is built with UNRESOLVED translatable name/lore on purpose; the packet layer resolves
        // it per recipient. The lang argument is therefore not used to bake a language in here.
        final ItemStack itemStack = itemInstance.createItemStack();

        // Set name and attributes
        itemStack.setData(DataComponentTypes.ITEM_NAME, getName());

//        // Tooltip
        TooltipDisplay.Builder tooltipBuilder = TooltipDisplay.tooltipDisplay();
        if (itemStack.hasData(DataComponentTypes.TOOLTIP_DISPLAY)) {
            final TooltipDisplay existing = Objects.requireNonNull(itemStack.getData(DataComponentTypes.TOOLTIP_DISPLAY));
            tooltipBuilder = TooltipDisplay.tooltipDisplay()
                    .hiddenComponents(existing.hiddenComponents())
                    .hideTooltip(existing.hideTooltip());
        }
        tooltipBuilder.addHiddenComponents(DataComponentTypes.EQUIPPABLE,
                DataComponentTypes.ENCHANTMENTS,
                DataComponentTypes.BANNER_PATTERNS,
                DataComponentTypes.INSTRUMENT,
                DataComponentTypes.BASE_COLOR,
                DataComponentTypes.UNBREAKABLE,
                DataComponentTypes.CAN_BREAK,
                DataComponentTypes.CAN_PLACE_ON,
                DataComponentTypes.ATTRIBUTE_MODIFIERS,
                DataComponentTypes.CHARGED_PROJECTILES,
                DataComponentTypes.BLOCK_DATA
        );
        itemStack.setData(DataComponentTypes.TOOLTIP_DISPLAY, tooltipBuilder.build());

        // Attack speed has to survive the wipe below. The client simulates held-item attribute modifiers itself
        // to draw the attack indicator, so if the view drops the material's contribution while the canonical
        // stack still carries it, the indicator fills at a different rate than the server's swing ticker.
        // Read through the data component rather than the meta: for an untouched item the material's modifiers
        // are implicit defaults and never appear in ItemMeta, but writing any modifier below suppresses them.
        final List<AttributeModifier> attackSpeedModifiers = new ArrayList<>();
        final ItemAttributeModifiers canonicalAttributes = itemStack.getData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (canonicalAttributes != null) {
            for (ItemAttributeModifiers.Entry entry : canonicalAttributes.modifiers()) {
                if (entry.attribute().equals(Attribute.ATTACK_SPEED)) {
                    attackSpeedModifiers.add(entry.modifier());
                }
            }
        }

        // lol bug so we can hide attributes
        final ItemMeta meta = itemStack.getItemMeta();
        if (meta == null) return itemStack;
        for (EquipmentSlot value : EquipmentSlot.values()) {
            meta.removeAttributeModifier(value);
        }
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, DUMMY_ATTR); // This is necessary as of 1.20.6
        for (AttributeModifier attackSpeedModifier : attackSpeedModifiers) {
            meta.addAttributeModifier(Attribute.ATTACK_SPEED, attackSpeedModifier);
        }
        itemStack.setItemMeta(meta);
        // end lol bug

        itemStack.addItemFlags(ItemFlag.HIDE_ARMOR_TRIM,
                ItemFlag.HIDE_ATTRIBUTES,
                ItemFlag.HIDE_UNBREAKABLE);

        // Clear pdc. The keys are copied first: Bukkit only promises an unmodifiable set, which may be a live view
        itemStack.editPersistentDataContainer(pdc -> {
            for (NamespacedKey key : List.copyOf(pdc.getKeys())) {
                pdc.remove(key);
            }
        });

        // if lore is available, write it on the requested page (unresolved; localized later at the packet boundary)
        final ItemLoreRenderer loreRenderer = itemInstance.getLoreRenderer();
        if (loreRenderer != null) {
            final int resolvedPage = page != null ? LorePages.clamp(itemInstance, page) : LorePages.mostRelevant(itemInstance);
            loreRenderer.write(itemInstance, itemStack, resolvedPage);
        }

        // Write all item stack renderers
        for (ItemStackRenderer renderer : itemInstance.getBaseItem().getItemStackRenderers()) {
            renderer.write(itemInstance, itemStack);
        }
        return itemStack;
    }
}
