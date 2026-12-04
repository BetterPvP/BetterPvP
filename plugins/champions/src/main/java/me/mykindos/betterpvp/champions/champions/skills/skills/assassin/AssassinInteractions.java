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
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ShockingStrikesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ViperStrikesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.PhantomBladeInteraction;

/**
 * The assassin skills that run on interactions (CLANS-227; Phantom Blade and the bow skills with the shared projectile
 * path, CLANS-218). A skill listed here runs as its interaction, and its class holds only config and description; the
 * rest of the role still runs on listeners until it moves.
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
}
