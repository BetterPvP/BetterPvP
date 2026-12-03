package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.MELEE)
public class Sacrifice extends Skill implements PassiveSkill, OffensiveSkill, DamageSkill {

    private double basePercentage;

    private double percentageIncreasePerLevel;

    @Inject
    Sacrifice(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Sacrifice";
    }

    @Override
    public Component[] getDescription(int level) {
        Component percentage = getValueComponent(this::getPercentage, level, 100, 0, "%");
        return Translations.componentLines(
                "champions.skill.knight.sacrifice.description",
                percentage,
                percentage
        );
    }

    public double getPercentage(int level) {
        return basePercentage + ((level - 1) * percentageIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }


    @EventHandler(priority = EventPriority.HIGH)
    public void onHit(DamageEvent event) {
        if (event.isCancelled()) return;
        if (event.getBukkitCause() != DamageCause.ENTITY_ATTACK) return;
        if (event.getDamager() instanceof Player damager) {
            int level = getLevel(damager);
            if (level > 0) {
                event.addModifier(new SkillDamageModifier.Multiplier(this, (1.0 + getPercentage(level))));
            }

        }

        if (event.getDamagee() instanceof Player damagee) {
            int level = getLevel(damagee);
            if (level > 0) {
                event.addModifier(new SkillDamageModifier.Multiplier(this, (1.0 + getPercentage(level))));
            }
        }
    }
    public void loadSkillConfig() {
        basePercentage = getConfig("basePercentage", 0.08, Double.class);
        percentageIncreasePerLevel = getConfig("percentageIncreasePerLevel", 0.08, Double.class);
    }
}
