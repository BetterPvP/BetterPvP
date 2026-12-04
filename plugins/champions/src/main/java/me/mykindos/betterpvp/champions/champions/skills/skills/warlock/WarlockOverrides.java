package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodPactInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodshedInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphereInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.CrimsonTideInteraction;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;

/**
 * The Warlock's skill-specific behaviour overrides (CLANS-228): Crimson Tide rewrites Blood Sphere, Blood Pact rewrites
 * Bloodshed. Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
 */
@Module
public interface WarlockOverrides {

    @Provides
    @IntoSet
    static SkillOverride crimsonTide(BloodSphereInteraction bloodSphere, SkillLevelService levels, SkillCosts costs,
                                     ActorStateStore state, ClientManager clients) {
        return SkillOverride.ofSkill("crimson-tide", bloodSphere.getSkill(),
                tier -> new CrimsonTideInteraction(bloodSphere, levels, costs, state,
                        player -> clients.search().online(player).getGamer().isHoldingRightClick()));
    }

    @Provides
    @IntoSet
    static SkillOverride bloodPact(BloodshedInteraction bloodshed, SkillLevelService levels, SkillCosts costs,
                                   DamageEventProcessor damage) {
        return SkillOverride.ofSkill("blood-pact", bloodshed.getSkill(),
                tier -> new BloodPactInteraction(bloodshed, levels, costs, damage,
                        tier.getAugment().value("damage", tier.getTier())));
    }
}
