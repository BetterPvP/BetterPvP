package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrier;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Bloodshed;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Cleanse;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Clone;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.TormentedSoil;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.BloodCompass;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Bloodthirst;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Frailty;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Gravebind;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Impotence;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Siphon;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBonds;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphere;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Grasp;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Leech;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Wreath;

import java.util.List;

/**
 * Every warlock skill. A skill that is not listed here is never loaded.
 */
@Singleton
public final class WarlockSkills {

    @Getter
    private final List<Skill> skills;

    @Inject
    WarlockSkills(BloodBarrier bloodBarrier,
            Bloodshed bloodshed,
            Cleanse cleanse,
            Clone clone,
            TormentedSoil tormentedSoil,
            BloodCompass bloodCompass,
            Bloodthirst bloodthirst,
            Frailty frailty,
            Gravebind gravebind,
            Impotence impotence,
            Siphon siphon,
            SoulBonds soulBonds,
            BloodSphere bloodSphere,
            Grasp grasp,
            Leech leech,
            Wreath wreath) {
        this.skills = List.of(bloodBarrier, bloodshed, cleanse, clone, tormentedSoil, bloodCompass, bloodthirst,
                frailty, gravebind, impotence, siphon, soulBonds, bloodSphere, grasp, leech, wreath);
    }

}
