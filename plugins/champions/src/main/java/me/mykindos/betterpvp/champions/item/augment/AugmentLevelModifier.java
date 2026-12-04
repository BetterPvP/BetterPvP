package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelModifier;
import org.bukkit.entity.Player;

/**
 * The bonus levels of level augments (CLANS-216), such as Axe Mastery's +2 axe skill levels: the sum over every copy
 * of every level augment that applies to the skill, as {@link AugmentResolver} resolves them. The weapon's crystals
 * count only while it is held, armour crystals add up over all worn pieces.
 * <p>
 * Unlike the booster weapon, this raises passives too: Passive Mastery is the only thing that raises a passive with no
 * toggle. The bonus has no cap, so a skill can go past its max level.
 */
@Singleton
public class AugmentLevelModifier implements SkillLevelModifier {

    /** A provider, because the resolver's chain provider builds skill interactions that read skill levels. */
    private final Provider<AugmentResolver> resolver;

    @Inject
    AugmentLevelModifier(Provider<AugmentResolver> resolver) {
        this.resolver = resolver;
    }

    @Override
    public int getBonusLevels(Player player, Skill skill) {
        return resolver.get().getAugments(player, skill).bonusLevels();
    }

}
