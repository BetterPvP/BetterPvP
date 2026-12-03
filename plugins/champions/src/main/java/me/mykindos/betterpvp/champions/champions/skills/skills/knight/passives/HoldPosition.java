package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownToggleSkill;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Random;

@Singleton
@SkillTags(SkillTag.BUFF)
public class HoldPosition extends Skill implements CooldownToggleSkill, Listener {

    public double baseDuration;

    public double durationIncreasePerLevel;

    public int resistanceStrength;

    public int slownessStrength;


    @Inject
    HoldPosition(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Hold Position";
    }

    @Override
    public Component[] getDescription(int level) {
        Component resistance = Translations.component("champions.skill.effect.resistance",
                Component.text(UtilFormat.getRomanNumeral(resistanceStrength))).color(NamedTextColor.WHITE);
        Component slowness = Translations.component("champions.skill.effect.slowness",
                Component.text(UtilFormat.getRomanNumeral(slownessStrength))).color(NamedTextColor.WHITE);
        Component duration = getValueComponent(this::getDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component[] components = Translations.componentLines(
                "champions.skill.knight.hold-position.description",
                resistance,
                slowness,
                duration,
                cooldown
        );
        Component resistanceDetail = Translations.component("champions.skill.effect.resistance",
                Component.text(UtilFormat.getRomanNumeral(resistanceStrength))).color(NamedTextColor.WHITE);
        Component[] detail = Translations.componentLines(
                "champions.skill.knight.hold-position.detail",
                resistanceDetail,
                Component.text((resistanceStrength * 20) + "%", NamedTextColor.YELLOW)
        );
        Component[] result = new Component[components.length + 1 + detail.length];
        System.arraycopy(components, 0, result, 0, components.length);
        result[components.length] = Component.empty();
        System.arraycopy(detail, 0, result, components.length + 1, detail.length);
        return result;
    }

    public double getDuration(int level) {
        return baseDuration + (level - 1) * durationIncreasePerLevel;
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @EventHandler (priority = EventPriority.HIGHEST)
    public void onDamage(DamageEvent event) {
        if (event.isCancelled()) return;
        if (!(event.getDamagee() instanceof Player player)) return;
        if (!hasSkill(player)) return;

        if (player.hasPotionEffect(PotionEffectType.RESISTANCE)) {
            event.setKnockback(false);
        }
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }


    @Override
    public void toggle(Player player, int level) {
        long duration = (long) (getDuration(level) * 1000);
        championsManager.getEffects().addEffect(player, player, EffectTypes.RESISTANCE, resistanceStrength, duration);
        championsManager.getEffects().addEffect(player, player, EffectTypes.SLOWNESS, slownessStrength, duration);
        championsManager.getEffects().addEffect(player, player, EffectTypes.NO_JUMP, duration);
        championsManager.getEffects().addEffect(player, player, EffectTypes.NO_SPRINT, duration);
        player.setSprinting(false);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1F, 0.5F);

        long durationTicks = (long) (getDuration(level) * 20);
        new BukkitRunnable() {
            long ticksRun = 0;

            @Override
            public void run() {
                if (ticksRun > durationTicks || getLevel(player) <= 0) {
                    UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.ended", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(getLevel(player)), NamedTextColor.GREEN));
                    this.cancel();
                    return;
                }

                spawnMobSpellParticles(player);
                ticksRun++;
            }
        }.runTaskTimer(champions, 0, 1);
    }

    private void spawnMobSpellParticles(Player player) {
        Location loc = player.getLocation();
        Random random = UtilMath.RANDOM;
        for (int i = 0; i < 5; i++) {
            double x = loc.getX() + (random.nextDouble() - 0.5) * 0.9;
            double y = loc.getY() + (0.25 + (random.nextDouble() - 0.5) * 0.9);
            double z = loc.getZ() + (random.nextDouble() - 0.5) * 0.9;
            player.getWorld().spawnParticle(Particle.ENTITY_EFFECT, new Location(loc.getWorld(), x, y, z), 0, 0.5, 0.5, 0.5, 0, org.bukkit.Color.BLACK);
        }
    }

    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 4.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        slownessStrength = getConfig("slownessStrength", 3, Integer.class);
        resistanceStrength = getConfig("resistanceStrength", 2, Integer.class);
    }
}