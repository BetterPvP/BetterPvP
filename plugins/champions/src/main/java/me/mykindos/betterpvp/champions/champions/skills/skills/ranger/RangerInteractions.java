package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.AgilityInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurstInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WolfsFuryInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.LevitatingShotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.MarkOfTheWolfInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.RopedArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.StormSphereInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TetherShotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TriShotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BarbedArrowsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BarrageInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BioticQuiverInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.FarshotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HeavyArrowsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HuntersThrillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.KineticsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.LongshotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.PrecisionInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.SharpshooterInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.VitalitySporesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.BullseyeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.DisengageInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDaggerInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WolfsPounceInteraction;

/**
 * The ranger skills, all of which run on interactions (CLANS-228). Each skill class holds only config, description
 * and what the UI reads; its behaviour is the interaction bound here.
 */
@Module
public interface RangerInteractions {

    @Binds
    @IntoSet
    SkillInteraction<?> agility(AgilityInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> windBurst(WindBurstInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> wolfsFury(WolfsFuryInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> levitatingShot(LevitatingShotInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> explosiveArrow(ExplosiveArrowInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> napalmArrow(NapalmArrowInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> ropedArrow(RopedArrowInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> stormSphere(StormSphereInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> tetherShot(TetherShotInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> markOfTheWolf(MarkOfTheWolfInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> triShot(TriShotInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> barbedArrows(BarbedArrowsInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> barrage(BarrageInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> bioticQuiver(BioticQuiverInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> farshot(FarshotInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> heavyArrows(HeavyArrowsInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> huntersThrill(HuntersThrillInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> kinetics(KineticsInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> longshot(LongshotInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> precision(PrecisionInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> sharpshooter(SharpshooterInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> vitalitySpores(VitalitySporesInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> bullseye(BullseyeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> disengage(DisengageInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> windDagger(WindDaggerInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> wolfsPounce(WolfsPounceInteraction interaction);
}
