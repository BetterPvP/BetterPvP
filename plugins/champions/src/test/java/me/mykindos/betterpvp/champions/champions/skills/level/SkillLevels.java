package me.mykindos.betterpvp.champions.champions.skills.level;

import me.mykindos.betterpvp.core.effects.EffectManager;

import java.util.Set;

/** The level service Champions builds, with its two modifiers, for tests that build skills by hand. */
public final class SkillLevels {

    private SkillLevels() {
    }

    public static SkillLevelService standard(EffectManager effects) {
        return new SkillLevelService(Set.of(new BoosterWeaponLevelModifier(), new SkillBoostEffectLevelModifier(effects)));
    }

}
