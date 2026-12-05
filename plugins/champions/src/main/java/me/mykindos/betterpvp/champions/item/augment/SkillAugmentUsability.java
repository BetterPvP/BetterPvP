package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Suppliers;
import dagger.Lazy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractions;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * {@link AugmentUsability} over the loaded skills and the bound behaviour overrides. Both are read when the pedestal
 * asks, not when the augments are registered: skills load after the augments do, and the overrides depend on the
 * skills' interactions. The overrides are read once, on the first check, and kept as the set of augments that have
 * one: each socket check asks for every skill, and building the bound set again each time rebuilds every override.
 */
@Singleton
public class SkillAugmentUsability implements AugmentUsability {

    private final Supplier<? extends Collection<? extends Skill>> skills;
    private final Function<@NotNull Skill, @Nullable SkillInteractionBinding> own;
    private final Supplier<Set<AugmentId>> implemented;

    /**
     * The overrides come lazily: building them needs the skills' interactions, which would otherwise make a cycle.
     */
    @Inject
    SkillAugmentUsability(ChampionsSkillManager skills, SkillInteractions interactions,
                          Lazy<Set<SkillOverride>> overrides) {
        this(() -> skills.getObjects().values(), interactions::get, overrides::get);
    }

    /**
     * @param skills    every skill
     * @param own       each skill's own behaviour, null for a skill not on interactions
     * @param overrides every behaviour override's implementation, read once when first needed
     */
    public SkillAugmentUsability(@NotNull Supplier<? extends Collection<? extends Skill>> skills,
                                 @NotNull Function<@NotNull Skill, @Nullable SkillInteractionBinding> own,
                                 @NotNull Supplier<? extends Collection<SkillOverride>> overrides) {
        this.skills = skills;
        this.own = own;
        this.implemented = Suppliers.memoize(() -> overrides.get().stream()
                .map(SkillOverride::getAugmentId)
                .collect(Collectors.toUnmodifiableSet()));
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
     * and rewrites the skill's own behaviour
     */
    private boolean changes(@NotNull SkillAugment augment, @NotNull Skill skill) {
        if (!augment.appliesTo(skill)) {
            return false;
        }
        if (!augment.getKind().isOverride()) {
            return true;
        }
        if (!implemented.get().contains(augment.getAugmentId())) {
            return false;
        }
        final SkillInteractionBinding base = own.apply(skill);
        return base != null && augment.rewrites(skill, base);
    }
}
