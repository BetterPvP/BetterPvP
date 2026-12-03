package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BullsCharge;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.MagneticAxe;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.ShieldSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.UnstoppableForce;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.Upheaval;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Cleave;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Deflection;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Fortitude;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.HoldPosition;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Rally;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Sacrifice;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Swordsmanship;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Thorns;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Vengeance;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Battlebind;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.DefensiveStance;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.HiltSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Ride;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Riposte;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.VanguardsMight;

import java.util.List;

/**
 * Every knight skill. A skill that is not listed here is never loaded.
 */
@Singleton
public final class KnightSkills {

    @Getter
    private final List<Skill> skills;

    @Inject
    KnightSkills(BullsCharge bullsCharge,
            MagneticAxe magneticAxe,
            ShieldSmash shieldSmash,
            UnstoppableForce unstoppableForce,
            Upheaval upheaval,
            Cleave cleave,
            Deflection deflection,
            Fortitude fortitude,
            HoldPosition holdPosition,
            Rally rally,
            Sacrifice sacrifice,
            Swordsmanship swordsmanship,
            Thorns thorns,
            Vengeance vengeance,
            Battlebind battlebind,
            DefensiveStance defensiveStance,
            HiltSmash hiltSmash,
            Ride ride,
            Riposte riposte,
            VanguardsMight vanguardsMight) {
        this.skills = List.of(bullsCharge, magneticAxe, shieldSmash, unstoppableForce, upheaval, cleave, deflection,
                fortitude, holdPosition, rally, sacrifice, swordsmanship, thorns, vengeance, battlebind,
                defensiveStance, hiltSmash, ride, riposte, vanguardsMight);
    }

}
