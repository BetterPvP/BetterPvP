package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.AllArgsConstructor;
import lombok.Data;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargeSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.MovementSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.util.RayTraceResult;

import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.WeakHashMap;

@Singleton
public class WolfsPounce extends ChargeSkill implements InteractSkill, CooldownSkill, OffensiveSkill, MovementSkill, DamageSkill {
    private final WeakHashMap<Player, Pounce> pounces = new WeakHashMap<>();
    private final DamageEventProcessor damageEventProcessor;
    private final DisplayObject<Component> actionBarComponent = ChargeData.getActionBar(this,
            charging,
            gamer -> true);

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseSlowDuration;
    private double slowDurationIncreasePerLevel;
    private int slowStrength;

    @Inject
    WolfsPounce(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Wolfs Pounce";
    }

    @Override
    public Component[] getDescription(int level) {
        Component chargePerSecond = getValueComponent(this::getChargePerSecond, level, 0);
        Component damage = getValueComponent(this::getDamage, level);
        Component slowDuration = getValueComponent(this::getSlowDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slownessII = Translations.component("champions.skill.effect.slowness",
                Component.text("II")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.wolfs-pounce.description", chargePerSecond, damage, slowDuration, cooldown, slownessII);
    }

    public double getSlowDuration(int level) {
        return baseSlowDuration + ((level -1) * slowDurationIncreasePerLevel);
    }

    private double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1d) * cooldownDecreasePerLevel;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        return !charging.containsKey(gamer.getPlayer()) && isHolding(gamer.getPlayer());
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }

    public boolean use(Player player, ChargeData chargeData, int level) {
        UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.used", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));

        // Velocity
        final double charge = chargeData.getCharge();
        final double strength = 0.4 + (1.4 * charge);
        VelocityData velocityData = new VelocityData(player.getLocation().getDirection(), strength, false, 0.0, 0.2, 0.4 + (0.9 * charge), true);
        UtilVelocity.velocity(player, null, velocityData);

        // Pounce log
        pounces.put(player, new Pounce(chargeData, level, player.getLocation(), -1));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WOLF_AMBIENT, 1f, 0.8f + (1.2f * (float) charge));

        // Cooldown
        championsManager.getCooldowns().removeCooldown(player, getName(), true);
        championsManager.getCooldowns().use(player,
                getName(),
                getCooldown(player, level),
                true,
                true,
                isCancellable(),
                this::shouldDisplayActionBar);
        return true;
    }

    private void collide(Player damager, LivingEntity damagee, Pounce pounce) {
        final int level = pounce.getLevel();
        double damage = getDamage(level) * pounce.getData().getCharge();

        // Effects & Damage
        damageEventProcessor.processDamageEvent(new DamageEvent(damagee, damager, null, new SkillDamageCause(this),
                damage, getName()));
        championsManager.getEffects().addEffect(damagee, damager, EffectTypes.SLOWNESS, slowStrength, (long) (getSlowDuration(level) * 1000));

        // Cues
        UtilMessage.message(damager, getClassType().getDisplayName(), "champions.skill.hit-target", Component.text(damagee.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
        UtilMessage.message(damagee, getClassType().getDisplayName(), "champions.skill.hit-by", Component.text(damager.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
        damager.getWorld().playSound(damager.getLocation(), Sound.ENTITY_WOLF_AMBIENT, 0.5f, 0.5f);
    }

    @EventHandler
    public void onDamageReceived(DamageEvent event) {
        if (event.isCancelled() || !(event.getDamagee() instanceof Player player)) {
            return;
        }

        if (hasSkill(player) && charging.containsKey(player)) {
            charging.get(player).setCharge(0);
            // Cues
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.ranger.wolfs-pounce.interrupted", getDisplayName().color(NamedTextColor.GREEN));
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WOLF_WHINE, 0.6f, 1.2f);
        }
    }

    @UpdateEvent
    public void checkCollide() {
        // Collision check
        final Iterator<Player> iterator = pounces.keySet().iterator();
        while (iterator.hasNext()) {
            final Player player = iterator.next();
            if (player == null || !player.isOnline()) {
                iterator.remove();
                continue;
            }

            // Mark as grounded if they're on the ground
            // If they're grounded for more than 250ms, remove them
            final Pounce pounce = pounces.get(player);
            if (pounce.getGroundTime() == -1 && (Footing.isGrounded(player) || Footing.isInLiquid(player))) {
                pounce.setGroundTime(System.currentTimeMillis());
            } else if (pounce.getGroundTime() != -1 && UtilTime.elapsed(pounce.getGroundTime(), 250)) {
                iterator.remove();
                continue;
            }

            // Passive particles while flying
            final Location playerLoc = player.getLocation();
            Particle.CRIT.builder()
                    .count(3)
                    .speed(0)
                    .offset(0.6, 0.6, 0.6)
                    .location(playerLoc)
                    .receivers(60)
                    .spawn();

            // See if they collided with anyone
            final Location midBody = playerLoc.clone().add(0, player.getHeight() / 2, 0);
            final List<LivingEntity> enemies = UtilEntity.getNearbyEnemies(player, midBody, 1.5);
            final Optional<LivingEntity> hit = enemies.stream().findFirst().or(() -> UtilEntity.interpolateCollision(
                    pounce.getLastLocation(),
                    playerLoc,
                    0.6f,
                    ent -> UtilEntity.IS_ENEMY.test(player, ent)
            ).map(RayTraceResult::getHitEntity).map(LivingEntity.class::cast));

            // If they didn't collide with anyone, continue
            if (hit.isEmpty()) {
                pounce.setLastLocation(playerLoc);
                continue;
            }

            // Collide
            iterator.remove();
            collide(player, hit.get(), pounce);
        }
    }


    public TickBehavior getTickBehavior(Player player, ChargeData data, int level) {
        Gamer gamer = championsManager.getClientManager().search().online(player).getGamer();
        if (!(isHolding(player) && gamer.isHoldingRightClick())) {
            return TickBehavior.USE;
        }
        if (!Footing.isGrounded(player, 2)){
            if (data.canSendMessage()) {
                UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.ranger.wolfs-pounce.air", getDisplayName().color(NamedTextColor.GREEN));
                data.messageSent();
            }
            return TickBehavior.PAUSE;
        }
        return TickBehavior.TICK;
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 3.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.5, Double.class);
        baseSlowDuration = getConfig("baseSlowDuration", 3.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.0, Double.class);

        slowStrength = getConfig("slowStrength", 2, Integer.class);
    }

    @Data
    @AllArgsConstructor
    private static class Pounce {
        private final ChargeData data;
        private final int level;
        private Location lastLocation;
        private long groundTime;
    }}
