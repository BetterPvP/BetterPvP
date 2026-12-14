package me.mykindos.betterpvp.champions.champions.skills.level;

import me.mykindos.betterpvp.core.effects.EffectManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The level service Champions builds, with its two modifiers, for tests that build skills by hand. */
public final class SkillLevels {

    private SkillLevels() {
    }

    /**
     * @return a level service with only {@code modifiers}
     */
    public static SkillLevelService of(SkillLevelModifier... modifiers) {
        return new SkillLevelService(Set.of(modifiers));
    }

    public static SkillLevelService standard(EffectManager effects) {
        return new SkillLevelService(Set.of(new BoosterWeaponLevelModifier(), new SkillBoostEffectLevelModifier(effects)));
    }

    /**
     * @return the level service with the booster and skill boost modifiers {@link SkillLevelModule} binds, plus
     * {@code more}, such as the augment level modifier
     */
    public static SkillLevelService standard(EffectManager effects, SkillLevelModifier... more) {
        final Set<SkillLevelModifier> modifiers = new HashSet<>(List.of(new BoosterWeaponLevelModifier(),
                new SkillBoostEffectLevelModifier(effects)));
        modifiers.addAll(List.of(more));
        return new SkillLevelService(modifiers);
    }

}
