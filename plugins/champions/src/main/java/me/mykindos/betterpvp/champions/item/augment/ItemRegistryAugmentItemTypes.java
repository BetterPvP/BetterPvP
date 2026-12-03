package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Reads an item's skill weapon type from its key in the item registry, the same keys {@link SkillWeapons} reads from
 * an item stack, and its role from its armour material.
 */
final class ItemRegistryAugmentItemTypes implements AugmentItemTypes {

    private static final List<EquipmentSlot> ARMOR_SLOTS =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private final ItemRegistry itemRegistry;

    ItemRegistryAugmentItemTypes(ItemRegistry itemRegistry) {
        this.itemRegistry = itemRegistry;
    }

    @Override
    public @Nullable SkillType weaponType(@NotNull Item item) {
        final BaseItem baseItem = baseItem(item);
        if (baseItem == null) {
            return null;
        }
        final NamespacedKey key = itemRegistry.getKey(baseItem);
        return key == null ? null : SkillWeapons.getTypeFromKey(key.getKey());
    }

    @Override
    public boolean isArmor(@NotNull Item item) {
        return item.getItemGroup() == ItemGroup.ARMOR;
    }

    @Override
    public @Nullable Role armorRole(@NotNull Item item) {
        final BaseItem baseItem = baseItem(item);
        if (baseItem == null) {
            return null;
        }
        final Material material = baseItem.getModel().getType();
        for (Role role : Role.values()) {
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                if (role.getMaterial(slot) == material) {
                    return role;
                }
            }
        }
        return null;
    }

    private static @Nullable BaseItem baseItem(Item item) {
        if (item instanceof ItemInstance instance) {
            return instance.getBaseItem();
        }
        return item instanceof BaseItem baseItem ? baseItem : null;
    }
}
