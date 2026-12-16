package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Whether an augment could change any skill an item can be used with, so the Imbuement Pedestal refuses a crystal
 * that would sit in its socket doing nothing (see {@link SkillAugmentTier#getSocketRefusal}).
 * <p>
 * <b>By the kind of item, not by a build.</b> An item outlives any build: a bow is used by whichever bow skill its
 * holder has equipped now or later, on any role. So a weapon counts every skill of its weapon type, whatever role
 * has it, and an armour piece every passive of its role (or of every role, if it is no role's). An augment is usable
 * on the item when at least one of those skills is one it {@link SkillAugment#appliesTo applies to} and, for a
 * behaviour override, one its implementation can change ({@link SkillOverride#targets}): Multishot on an axe is
 * refused while no axe skill fires through the shared projectile path.
 */
public interface AugmentUsability {

    /** Every augment is usable on every item it fits, for tests and for when skills aren't known. */
    AugmentUsability ANYWHERE = new AugmentUsability() {
        @Override
        public boolean usableOnWeapon(@NotNull SkillAugment augment, @NotNull SkillType weaponType) {
            return true;
        }

        @Override
        public boolean usableOnArmor(@NotNull SkillAugment augment, @Nullable Role role) {
            return true;
        }
    };

    /**
     * @return whether the augment could change any skill of the weapon type
     */
    boolean usableOnWeapon(@NotNull SkillAugment augment, @NotNull SkillType weaponType);

    /**
     * @param role the armour's role, or null for armour that is no role's
     * @return whether the augment could change any passive worn with that armour
     */
    boolean usableOnArmor(@NotNull SkillAugment augment, @Nullable Role role);
}
