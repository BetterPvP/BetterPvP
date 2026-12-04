package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SeismicSlamInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SkullsplitterInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.TakedownInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.ThreateningShoutInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.AdrenalineInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.BloodlustInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.ColossusInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.CripplingBlowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.FortifyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.IntimidationInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.OverwhelmInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.StampedeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.BattleTauntInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.FleshHookInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.WhirlwindSwordInteraction;

/**
 * The brute skills, all of which run on interactions (CLANS-228). Each skill class holds only config, description
 * and what the UI reads; its behaviour is the interaction bound here.
 */
@Module
public interface BruteInteractions {

    @Binds
    @IntoSet
    SkillInteraction<?> seismicSlam(SeismicSlamInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> skullsplitter(SkullsplitterInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> takedown(TakedownInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> threateningShout(ThreateningShoutInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> adrenaline(AdrenalineInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> bloodlust(BloodlustInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> colossus(ColossusInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> cripplingBlow(CripplingBlowInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> fortify(FortifyInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> intimidation(IntimidationInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> overwhelm(OverwhelmInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> stampede(StampedeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> battleTaunt(BattleTauntInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> fleshHook(FleshHookInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> whirlwindSword(WhirlwindSwordInteraction interaction);
}
