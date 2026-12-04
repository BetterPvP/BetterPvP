package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;

/**
 * The global skills, all of which run on interactions (CLANS-228). Each skill class holds only config, description
 * and what the UI reads; its behaviour is the interaction bound here. Augments don't target global skills: this is
 * for consistency, so no skill keeps a path of its own.
 */
@Module
public interface GlobalInteractions {

    @Binds
    @IntoSet
    SkillInteraction<?> breakFall(BreakFallInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> energyPool(EnergyPoolInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> fastRecovery(FastRecoveryInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> levelField(LevelFieldInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> swim(SwimInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> tranquility(TranquilityInteraction interaction);
}
