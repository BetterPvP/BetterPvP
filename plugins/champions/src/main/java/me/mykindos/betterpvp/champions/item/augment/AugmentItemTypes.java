package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.item.Item;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What kind of item an Augment Crystal is being socketed into, as far as skills are concerned.
 */
public interface AugmentItemTypes {

    /**
     * @return the skill type {@code item} uses as a weapon, or null if it is not a skill weapon
     */
    @Nullable SkillType weaponType(@NotNull Item item);

    /**
     * @return whether {@code item} is a piece of armour
     */
    boolean isArmor(@NotNull Item item);

    /**
     * @return the role whose armour {@code item} is, or null if it is no role's armour
     */
    @Nullable Role armorRole(@NotNull Item item);
}
