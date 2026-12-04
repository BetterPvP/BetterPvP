package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.BlinkInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.MarkedForDeathInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.SilencingArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.SmokeArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.ToxicArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.FlashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.LeapInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.BackstabInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ComboAttackInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.RecallInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SilencingStrikesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBombInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ShockingStrikesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ViperStrikesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.EvadeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.ExcessiveForceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.IllusionInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.PhantomBladeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.SeverInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.SlashInteraction;

/**
 * The assassin skills, each on its interaction (CLANS-227 and CLANS-228; Phantom Blade and the bow skills with the
 * shared projectile path, CLANS-218). A skill listed here runs as its interaction, and its class holds only config and
 * description. Every assassin skill that is loaded is listed.
 */
@Module
public interface AssassinInteractions {

    @Binds
    @IntoSet
    SkillInteraction<?> leap(LeapInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> blink(BlinkInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> flash(FlashInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> backstab(BackstabInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> shockingStrikes(ShockingStrikesInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> viperStrikes(ViperStrikesInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> phantomBlade(PhantomBladeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> silencingArrow(SilencingArrowInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> markedForDeath(MarkedForDeathInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> smokeArrow(SmokeArrowInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> toxicArrow(ToxicArrowInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> comboAttack(ComboAttackInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> silencingStrikes(SilencingStrikesInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> recall(RecallInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> smokeBomb(SmokeBombInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> evade(EvadeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> excessiveForce(ExcessiveForceInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> illusion(IllusionInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> sever(SeverInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> slash(SlashInteraction interaction);
}
