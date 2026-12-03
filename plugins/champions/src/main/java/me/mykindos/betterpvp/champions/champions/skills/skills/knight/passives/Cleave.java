package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.types.CrowdControlSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.MELEE;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.MELEE)
public class Cleave extends Skill implements PassiveSkill, Listener, OffensiveSkill, CrowdControlSkill {

    private double baseDistance;
    private double distanceIncreasePerLevel;
    private double percentageOfDamage;
    private double percentageOfDamageIncreasePerLevel;
    private int maxEnemiesHit;
    private int maxEnemiesHitIncreasePerLevel;

    private final DamageEventProcessor damageEventProcessor;

    @Inject
    Cleave(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Cleave";
    }

    @Override
    public Component[] getDescription(int level) {
        Component percentage = getValueComponent(this::getPercentageOfDamage, level, 100, 0, "%");
        Component distance = getValueComponent(this::getDistance, level);
        Component enemies = Component.text(
                String.valueOf(getMaxEnemiesHit(level)),
                NamedTextColor.YELLOW
        );
        return Translations.componentLines(
                "champions.skill.knight.cleave.description",
                percentage,
                distance,
                enemies
        );
    }

    public double getPercentageOfDamage(int level) {
        return percentageOfDamage + ((level - 1) * percentageOfDamageIncreasePerLevel);
    }

    public int getMaxEnemiesHit(int level) {
        return maxEnemiesHit + ((level - 1) * maxEnemiesHitIncreasePerLevel);
    }

    public double getDistance(int level) {
        return baseDistance + ((level - 1) * distanceIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @EventHandler
    public void onCustomDamage(DamageEvent event) {
        if (event.isCancelled()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (event.getCause() instanceof SkillDamageCause) return; // no skills triggering cleave
        if (!(event.getDamager() instanceof Player damager)) return;
        if (!SkillWeapons.isHolding(damager, SkillType.AXE)) return;
        if (event.hasReason(getName())) return; // Don't get stuck in an endless damage loop
        if (UtilEntity.isPlayerSpawned(event.getDamagee())) return;

        int level = getLevel(damager);

        int enemiesHit = 0;
        if (level > 0) {
            event.getDamagee().getWorld().spawnParticle(Particle.SWEEP_ATTACK, event.getDamagee().getLocation().add(0, 0.5, 0), 1, 0, 0, 0, 0);
            for (var target : UtilEntity.getNearbyEntities(damager, event.getDamagee().getLocation(), getDistance(level), EntityProperty.ENEMY)) {
                if (target.get().equals(event.getDamagee())) continue;
                if (!damager.hasLineOfSight(target.getKey())) continue;
                if (enemiesHit >= getMaxEnemiesHit(level)) continue;

                DamageEvent cde = new DamageEvent(target.getKey(),
                        damager,
                        null,
                        new SkillDamageCause(this).withCategory(MELEE).withKnockback(true),
                        event.getDamage() * getPercentageOfDamage(level),
                        getName());
                cde.getDurabilityParameters().disableAttackerDurability();
                damageEventProcessor.processDamageEvent(cde);
                enemiesHit++;
            }
        }
    }

    @Override
    public void loadSkillConfig() {
        baseDistance = getConfig("baseDistance", 3.0, Double.class);
        distanceIncreasePerLevel = getConfig("distanceIncreasePerLevel", 0.0, Double.class);
        percentageOfDamage = getConfig("percentageOfDamage", 0.5, Double.class);
        percentageOfDamageIncreasePerLevel = getConfig("percentageOfDamageIncreasePerLevel", 0.25, Double.class);
        maxEnemiesHit = getConfig("maxEnemiesHit", 5, Integer.class);
        maxEnemiesHitIncreasePerLevel = getConfig("maxEnemiesHitIncreasePerLevel", 0, Integer.class);
    }
}
