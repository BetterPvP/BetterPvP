package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;

/**
 * Swarm, a channel on right click with a sword: while the mage holds it, bats fly out where they look, hurting and
 * shocking the enemies they reach. Its behaviour is {@link SwarmInteraction}; this class holds its config and
 * description.
 */
@Singleton
public class Swarm extends Skill implements ChannelledSkill, EnergyChannelSkill {

    @Getter
    private double batLifespan;

    @Getter
    private double batDamage;

    @Inject
    Swarm(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Swarm";
    }

    @Override
    public Component[] getDescription(int level) {
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        return Translations.componentLines("champions.skill.mage.swarm.description", energy);
    }

    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public float getBaseEnergy(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }


    /**
     * @return whether a bat at {@code loc} touches {@code player}
     */
    public static boolean hitPlayer(Location loc, LivingEntity player) {
        if (loc.add(0, -loc.getY(), 0).toVector().subtract(player.getLocation()
                .add(0, -player.getLocation().getY(), 0).toVector()).length() < 0.8D) {
            return true;
        }
        if (loc.add(0, -loc.getY(), 0).toVector().subtract(player.getLocation()
                .add(0, -player.getLocation().getY(), 0).toVector()).length() < 1.2) {
            return (loc.getY() > player.getLocation().getY()) && (loc.getY() < player.getEyeLocation().getY());
        }
        return false;
    }


    @Override
    public void loadSkillConfig() {
        batLifespan = getConfig("batLifespan", 2.0, Double.class);
        batDamage = getConfig("batDamage", 1.0, Double.class);
    }
}
