package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * {@link AugmentUsability} over the loaded skills and the bound behaviour overrides. Both are read when the pedestal
 * asks, not when the augments are registered: skills load after the augments do, and the overrides depend on the
 * skills' interactions.
 */
@Singleton
public class SkillAugmentUsability implements AugmentUsability {

    private final Supplier<? extends Collection<? extends Skill>> skills;
    private final Supplier<? extends Collection<SkillOverride>> overrides;

    @Inject
    SkillAugmentUsability(ChampionsSkillManager skills, Provider<Set<SkillOverride>> overrides) {
        this(() -> skills.getObjects().values(), overrides::get);
    }

    /**
     * @param skills    every skill
     * @param overrides every behaviour override's implementation
     */
    public SkillAugmentUsability(@NotNull Supplier<? extends Collection<? extends Skill>> skills,
                                 @NotNull Supplier<? extends Collection<SkillOverride>> overrides) {
        this.skills = skills;
        this.overrides = overrides;
    }

    @Override
    public boolean usableOnWeapon(@NotNull SkillAugment augment, @NotNull SkillType weaponType) {
        return anyChanged(augment, skill -> skill.getType() == weaponType);
    }

    @Override
    public boolean usableOnArmor(@NotNull SkillAugment augment, @Nullable Role role) {
        return anyChanged(augment, skill -> skill.getType() != null && skill.getType().isPassive()
                && (role == null || skill.getClassType() == role));
    }

    private boolean anyChanged(@NotNull SkillAugment augment, @NotNull Predicate<Skill> usedWithItem) {
        for (Skill skill : skills.get()) {
            if (usedWithItem.test(skill) && changes(augment, skill)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return whether the augment changes the skill: it applies to it and, for an override, has an implementation
     * that can replace it
     */
    private boolean changes(@NotNull SkillAugment augment, @NotNull Skill skill) {
        if (!augment.appliesTo(skill)) {
            return false;
        }
        if (!augment.getKind().isOverride()) {
            return true;
        }
        for (SkillOverride override : overrides.get()) {
            if (SkillAugment.normaliseId(override.getAugmentId()).equals(augment.getId()) && override.targets(skill)) {
                return true;
            }
        }
        return false;
    }
}
