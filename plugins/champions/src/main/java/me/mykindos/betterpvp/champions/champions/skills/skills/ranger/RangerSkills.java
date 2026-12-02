package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.Agility;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurst;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WolfsFury;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.LevitatingShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.MarkOfTheWolf;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.RopedArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.StormSphere;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TetherShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TriShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BarbedArrows;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Barrage;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BioticQuiver;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Farshot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HeavyArrows;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HuntersThrill;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Kinetics;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Longshot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Precision;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Sharpshooter;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.VitalitySpores;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.Bullseye;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.Disengage;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDagger;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WolfsPounce;

import java.util.List;

/**
 * Every ranger skill. A skill that is not listed here is never loaded.
 */
@Singleton
public final class RangerSkills {

    @Getter
    private final List<Skill> skills;

    @Inject
    RangerSkills(Agility agility,
            WindBurst windBurst,
            WolfsFury wolfsFury,
            ExplosiveArrow explosiveArrow,
            LevitatingShot levitatingShot,
            MarkOfTheWolf markOfTheWolf,
            NapalmArrow napalmArrow,
            RopedArrow ropedArrow,
            StormSphere stormSphere,
            TetherShot tetherShot,
            TriShot triShot,
            BarbedArrows barbedArrows,
            Barrage barrage,
            BioticQuiver bioticQuiver,
            Farshot farshot,
            HeavyArrows heavyArrows,
            HuntersThrill huntersThrill,
            Kinetics kinetics,
            Longshot longshot,
            Precision precision,
            Sharpshooter sharpshooter,
            VitalitySpores vitalitySpores,
            Bullseye bullseye,
            Disengage disengage,
            WindDagger windDagger,
            WolfsPounce wolfsPounce) {
        this.skills = List.of(agility, windBurst, wolfsFury, explosiveArrow, levitatingShot, markOfTheWolf, napalmArrow,
                ropedArrow, stormSphere, tetherShot, triShot, barbedArrows, barrage, bioticQuiver, farshot, heavyArrows,
                huntersThrill, kinetics, longshot, precision, sharpshooter, vitalitySpores, bullseye, disengage,
                windDagger, wolfsPounce);
    }

}
