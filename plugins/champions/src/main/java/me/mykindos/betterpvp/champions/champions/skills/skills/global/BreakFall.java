package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

@Singleton
@SkillTags(SkillTag.BUFF)
public class BreakFall extends Skill implements PassiveSkill {

    private double baseDamageReduction;

    private double damageReductionIncreasePerLevel;

    @Inject
    BreakFall(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Break Fall";
    }

    @Override
    public Component[] getDescription(int level) {
        Component reduction = getValueComponent(this::getDamageReduction, level);
        return Translations.componentLines(
                "champions.skill.global.break-fall.description",
                reduction
        );
    }

    public double getDamageReduction(int level) {
        return baseDamageReduction + (damageReductionIncreasePerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return null;
    }

    @Override
    public SkillType getType() {

        return SkillType.GLOBAL;
    }

    @EventHandler (priority = EventPriority.HIGHEST)
    public void onFall(DamageEvent e) {
        if (!(e.getDamagee() instanceof Player player)) return;
        if (e.getBukkitCause() != DamageCause.FALL) return;

        int level = getLevel(player);
        if (level > 0) {
            double damageReduction = getDamageReduction(level);
            if (e.getDamage() <= damageReduction) {
                e.setCancelled(true);
            } else {
                e.addModifier(new SkillDamageModifier.Flat(this, -getDamageReduction(level)));
            }
        }
    }

    @Override
    public void loadSkillConfig() {
        baseDamageReduction = getConfig("baseDamageReduction", 3.0, Double.class);
        damageReductionIncreasePerLevel = getConfig("damageReductionIncreasePerLevel", 3.0, Double.class);
    }
}
