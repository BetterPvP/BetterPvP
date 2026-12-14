package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BullsChargeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.MagneticAxeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.ShieldSmashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.UnstoppableForceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.UpheavalInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.CleaveInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.DeflectionInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.FortitudeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.HoldPositionInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.RallyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.SacrificeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.SwordsmanshipInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.ThornsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.VengeanceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.BattlebindInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.DefensiveStanceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.HiltSmashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.RideInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.RiposteInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.VanguardsMightInteraction;

/**
 * The knight skills, all of which run on interactions (CLANS-228). Each skill class holds only config, description
 * and what the UI reads; its behaviour is the interaction bound here.
 */
@Module
public interface KnightInteractions {

    @Binds
    @IntoSet
    SkillInteraction<?> bullsCharge(BullsChargeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> magneticAxe(MagneticAxeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> shieldSmash(ShieldSmashInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> unstoppableForce(UnstoppableForceInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> upheaval(UpheavalInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> battlebind(BattlebindInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> defensiveStance(DefensiveStanceInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> hiltSmash(HiltSmashInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> ride(RideInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> riposte(RiposteInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> vanguardsMight(VanguardsMightInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> cleave(CleaveInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> deflection(DeflectionInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> fortitude(FortitudeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> holdPosition(HoldPositionInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> rally(RallyInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> sacrifice(SacrificeInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> swordsmanship(SwordsmanshipInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> thorns(ThornsInteraction interaction);

    @Binds
    @IntoSet
    SkillInteraction<?> vengeance(VengeanceInteraction interaction);
}
