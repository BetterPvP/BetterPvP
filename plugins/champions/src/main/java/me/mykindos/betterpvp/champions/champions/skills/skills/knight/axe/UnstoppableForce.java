package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CrowdControlSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.MovementSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilSound;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;

import java.util.Iterator;
import java.util.Optional;
import java.util.UUID;

@Singleton
@CustomLog
public class UnstoppableForce extends ChannelSkill implements InteractSkill, EnergyChannelSkill, CrowdControlSkill, MovementSkill, OffensiveSkill {

    private static final double DEFAULT_STEP_HEIGHT = 0.6;

    private final NamespacedKey stepHeightKey;
    private final DamageEventProcessor damageEventProcessor;

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double hitboxExpansion;

    @Inject
    UnstoppableForce(Champions champions, ChampionsManager championsManager,
                     DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.stepHeightKey = new NamespacedKey(champions, "unstoppable_force_step_height");
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Unstoppable Force";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component energy = getValueComponent(SkillStat.ENERGY, this::getEnergy, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.unstoppable-force.description",
                damage,
                energy,
                cooldown
        );
    }

    public double getDamage(int level) {
        return baseDamage + (damageIncreasePerLevel * (level - 1));
    }

    @Override
    public boolean activate(Player player, int level) {
        if (active.contains(player.getUniqueId())) {
            return true;
        }
        if (championsManager.getCooldowns().hasCooldown(player, getName())) {
            UtilMessage.message(player, "core.prefix.cooldown", "champions.skill.cooldown",
                    getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)),
                    Component.text(String.valueOf(Math.max(0, championsManager.getCooldowns().getAbilityRecharge(player, getName()).getRemaining())), NamedTextColor.GREEN));
            return false;
        }
        active.add(player.getUniqueId());
        applyStepHeight(player);
        return true;
    }

    @UpdateEvent
    public void doUnstoppableForce() {
        final Iterator<UUID> iterator = active.iterator();
        while (iterator.hasNext()) {
            Player player = Bukkit.getPlayer(iterator.next());
            if (player == null) {
                iterator.remove();
                continue;
            }


            Gamer gamer = championsManager.getClientManager().search().online(player).getGamer();
            if (!gamer.isHoldingRightClick()) {
                finishUnstoppableForce(player);
                iterator.remove();
                continue;
            }

            int level = getLevel(player);
            if (level <= 0) {
                finishUnstoppableForce(player);
                iterator.remove();
            } else if (!championsManager.getEnergy().use(player, getName(), getEnergy(player, level) / 20, true)) {
                finishUnstoppableForce(player);
                iterator.remove();
            } else if (!isHolding(player)) {
                finishUnstoppableForce(player);
                iterator.remove();

            }

            if (Footing.isGrounded(player)) {
                championsManager.getEffects().addEffect(player, EffectTypes.NO_JUMP, getName(), 1, 100, true);

                final Location newLocation = UtilPlayer.getMidpoint(player).clone();
                final double lookY = player.getLocation().getDirection().getY();

                // Keep forward speed pitch-independent while applying a downward Y cap to avoid bounce.
                VelocityData velocityData = new VelocityData(player.getLocation().getDirection().clone().setY(0.0D), 0.5, false, 0.0, lookY, -0.08D, false);
                UtilVelocity.velocity(player, null, velocityData);

                final Optional<LivingEntity> hit = UtilEntity.interpolateCollision(newLocation,
                                newLocation.clone().add(velocityData.getVector()),
                                (float) hitboxExpansion,
                                ent -> UtilEntity.IS_ENEMY.test(player, ent))
                        .map(RayTraceResult::getHitEntity).map(LivingEntity.class::cast);

                if (hit.isPresent()) {
                    final LivingEntity target = hit.get();
                    final DamageEvent cde = new DamageEvent(target, player, player, new SkillDamageCause(this),
                            getDamage(level), getName());
                    damageEventProcessor.processDamageEvent(cde);
                    if (!cde.isCancelled()) {
                        VelocityData targetVelocityData = new VelocityData(player.getLocation().getDirection(), 2, true, 0.4, 0.4, 0.4, true);
                        UtilVelocity.velocity(target, player, targetVelocityData, VelocityType.KNOCKBACK_CUSTOM);
                        player.getWorld().playSound(target.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 0.5f, 0.9f);
                    }
                }
            }
        }

    }

    @UpdateEvent(delay = 100)
    public void doSound() {
        for (UUID uuid : active) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && Footing.isGrounded(player)) {
                UtilSound.playSound(player.getWorld(), player, Sound.ENTITY_PLAYER_SMALL_FALL, 0.5f, 0.7f);
            }
        }
    }

    private void finishUnstoppableForce(Player player) {
        championsManager.getCooldowns().use(player, getName(), getCooldown(player, getLevel(player)), true,
                true, false, isHolding(player) && (getType() == SkillType.AXE));
        championsManager.getEffects().removeEffect(player, EffectTypes.NO_JUMP, getName());
        removeStepHeight(player);
    }

    private void applyStepHeight(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.STEP_HEIGHT);
        if (attribute != null && attribute.getModifier(stepHeightKey) == null) {
            double addition = 1.0 - DEFAULT_STEP_HEIGHT;
            attribute.addTransientModifier(new AttributeModifier(stepHeightKey, addition, AttributeModifier.Operation.ADD_NUMBER));
        }
    }

    private void removeStepHeight(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.STEP_HEIGHT);
        if (attribute != null) {
            attribute.removeModifier(stepHeightKey);
        }
    }

    @EventHandler
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        if (!active.contains(event.getEntity().getUniqueId())) return;

        var effect = event.getNewEffect();
        if (effect == null) return;

        if (effect.getType() == PotionEffectType.SLOWNESS || effect.getType() == PotionEffectType.LEVITATION) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onNegativeEffect(EffectReceiveEvent event) {
        if (!active.contains(event.getTarget().getUniqueId())) return;
        if (event.getEffect().getEffectType() == EffectTypes.STUN
                || event.getEffect().getEffectType() == EffectTypes.SILENCE
                || event.getEffect().getEffectType() == EffectTypes.SLOWNESS) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMeleeWhileCharging(DamageEvent event) {
        if (event.isCancelled()) return;
        if (!(event.getDamager() instanceof Player player)) return;
        if (!active.contains(player.getUniqueId())) return;

        if (event.getCause() instanceof SkillDamageCause skillDamageCause && skillDamageCause.getSkill() == this) {
            return;
        }

        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;

        event.cancel("Skill " + getName());
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    public double getCooldown(int level) {
        return Math.max(0.1, cooldown - ((level - 1) * cooldownDecreasePerLevel));
    }

    public float getBaseEnergy(int level) {
        return (float) (energy - ((level - 1) * energyDecreasePerLevel));
    }

    @Override
    public boolean isShieldInvisible() {
        return false;
    }

    @Override
    public boolean shouldShowShield(Player player) {
        return !championsManager.getCooldowns().hasCooldown(player, getName());
    }

    @Override
    public boolean canUse(Player player) {
        return isHolding(player);
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 4.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
        cooldown = getConfig("cooldown", 15.0, Double.class);
        cooldownDecreasePerLevel = getConfig("cooldownDecreasePerLevel", 1.0, Double.class);
        energy = getConfig("energy", 55, Integer.class);
        energyDecreasePerLevel = getConfig("energyDecreasePerLevel", 1.0, Double.class);
        hitboxExpansion = getConfig("hitboxExpansion", 0.3, Double.class);
    }
}
