package me.mykindos.betterpvp.champions.champions.skills.interaction;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.condition.ConditionResult;
import me.mykindos.betterpvp.core.interaction.condition.InteractionCondition;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Which drops toggle a skill: dropping a sword, an axe or another weapon, as {@code SkillActivationListener} decided for
 * toggle skills still on listeners. A toggle skill on interactions starts on {@code DROP_ITEM} with
 * {@link #weaponDropped()} as a start condition; a drop of anything else is left alone and the item falls.
 */
@Singleton
public class ToggleDrops {

    private final ItemFactory itemFactory;

    @Inject
    public ToggleDrops(ItemFactory itemFactory) {
        this.itemFactory = itemFactory;
    }

    /**
     * @return a start condition that holds when the dropped item is a weapon
     */
    public @NotNull InteractionCondition weaponDropped() {
        return (actor, context) -> {
            final Item dropped = context.getOrNull(InputMeta.DROPPED_ITEM);
            return dropped != null && isWeapon(dropped.getItemStack())
                    ? ConditionResult.success() : ConditionResult.fail();
        };
    }

    boolean isWeapon(@Nullable ItemStack item) {
        if (item == null) {
            return false;
        }
        final SkillType type = SkillWeapons.getTypeFrom(item);
        if (type == SkillType.SWORD || type == SkillType.AXE) {
            return true;
        }
        return itemFactory.fromItemStack(item)
                .map(instance -> instance.getBaseItem() instanceof WeaponItem)
                .orElse(false);
    }
}
