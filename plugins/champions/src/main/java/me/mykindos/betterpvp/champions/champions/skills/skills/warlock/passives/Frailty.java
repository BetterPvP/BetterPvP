package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.MELEE)
public class Frailty extends Skill implements PassiveSkill, OffensiveSkill {

    private final Set<UUID> active = new HashSet<>();

    private double baseHealthPercent;

    private double healthPercentIncreasePerLevel;

    private double baseDamagePercent;

    private double damagePercentIncreasePerLevel;

    @Inject
    Frailty(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Frailty";
    }

    @Override
    public Component[] getDescription(int level) {
        Component healthPercent = Component.text(String.format("%.0f", getHealthPercent(level) * 100), NamedTextColor.GREEN);
        Component damagePercent = Component.text(String.format("%.0f", getDamagePercent(level) * 100), NamedTextColor.GREEN);
        return Translations.componentLines("champions.skill.warlock.frailty.description", healthPercent, damagePercent);
    }

    public double getHealthPercent(int level) {
        return baseHealthPercent + ((level - 1) * healthPercentIncreasePerLevel);
    }

    public double getDamagePercent(int level) {
        return baseDamagePercent + ((level - 1) * damagePercentIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        active.add(player.getUniqueId());
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        active.remove(player.getUniqueId());
    }

    @UpdateEvent(delay = 1000)
    public void monitorActives() {
        active.removeIf(uuid -> {

            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                return !hasSkill(player);
            }

            return true;
        });

        Bukkit.getOnlinePlayers().forEach(player -> {
            if (hasSkill(player)) {
                active.add(player.getUniqueId());
            }
        });

    }

    @UpdateEvent(delay = 1000)
    public void onUpdate() {
        if (active.isEmpty()) return;
        active.forEach(uuid -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                int level = getLevel(player);
                if (level <= 0) return;
                for (LivingEntity target : UtilEntity.getNearbyEnemies(player, player.getLocation(), 5)) {
                    if (UtilPlayer.getHealthPercentage(target) < getHealthPercent(level)) {
                        championsManager.getEffects().addEffect(target, player, EffectTypes.WITHER, 1, 1500);
                    }
                }
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(DamageEvent event) {
        if (!event.isDamageeLiving()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamager() instanceof Player damager)) return;

        int level = getLevel(damager);
        if (level > 0) {
            if (event.getDamagee() instanceof Player damagee) {
                if (championsManager.getEffects().hasEffect(damagee, EffectTypes.IMMUNE)) {
                    return;
                }
            }

            final LivingEntity damagee = Objects.requireNonNull(event.getLivingDamagee());
            if (UtilPlayer.getHealthPercentage(damagee) < getHealthPercent(level)) {
                Location locationToPlayEffect = event.getDamagee().getLocation().add(0, 1, 0);
                event.getDamagee().getWorld().playEffect(locationToPlayEffect, Effect.COPPER_WAX_ON, 0);
                double damageIncrease = 1 + getDamagePercent(level);
                event.addModifier(new SkillDamageModifier.Multiplier(this, damageIncrease));
;
            }
        }

    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    public void loadSkillConfig() {
        baseHealthPercent = getConfig("baseHealthPercent", 0.40, Double.class);
        healthPercentIncreasePerLevel = getConfig("healthPercentIncreasePerLevel", 0.10, Double.class);

        baseDamagePercent = getConfig("baseDamagePercent", 0.2, Double.class);
        damagePercentIncreasePerLevel = getConfig("damagePercentIncreasePerLevel", 0.05, Double.class);
    }

}
