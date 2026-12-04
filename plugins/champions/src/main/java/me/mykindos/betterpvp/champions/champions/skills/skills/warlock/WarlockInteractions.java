package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrierInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodshedInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.CleanseInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.CloneInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.TormentedSoilInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.BloodCompassInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.BloodthirstInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.FrailtyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.GravebindInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.ImpotenceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SiphonInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBondsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphereInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.GraspInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.LeechInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.WreathInteraction;

/**
 * The warlock skills, all of which run on interactions (CLANS-228). Each skill class holds only config, description
 * and what the UI reads; its behaviour is the interaction bound here.
 */
@Module
public interface WarlockInteractions {

    @Binds
    @IntoSet
    SkillInteraction<?> bloodBarrier(BloodBarrierInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> bloodshed(BloodshedInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> cleanse(CleanseInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> clone(CloneInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> tormentedSoil(TormentedSoilInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> bloodSphere(BloodSphereInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> grasp(GraspInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> leech(LeechInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> wreath(WreathInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> bloodCompass(BloodCompassInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> bloodthirst(BloodthirstInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> frailty(FrailtyInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> gravebind(GravebindInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> impotence(ImpotenceInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> siphon(SiphonInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> soulBonds(SoulBondsInteraction interaction);
}
