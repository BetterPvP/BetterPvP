package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.block.BlockShapes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Static Lazer, a charge on right click with a sword: while the mage holds right click with the sword and has the
 * energy, it charges; once they let go (or run dry) it fires a beam that explodes on the first enemy or block in its
 * range, hurting every enemy near the blast that can see it by the damage times the charge.
 * <p>
 * The listener kept the charge in {@code ChargeSkill}'s map and ticked it in an updater; here the charge is a running
 * execution that keeps its {@link ChargeData} under {@link SkillInteraction#CHARGE}, where the charge bar reads it,
 * and {@link ChannelInterrupts} drop it unfired as {@code ChannelSkill}'s listeners did. The cooldown starts on the
 * click and starts again when it fires, as before. The damage, range and blast radius go through the stat lookup.
 */
@Singleton
public class StaticLazerInteraction extends SkillInteraction<StaticLazer> {

    private final ClientManager clients;
    private final EnergyService energy;
    private final CooldownManager cooldowns;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    StaticLazerInteraction(StaticLazer skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                           ClientManager clients, EnergyService energy, CooldownManager cooldowns,
                           DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.energy = energy;
        this.cooldowns = cooldowns;
        this.damageEventProcessor = damageEventProcessor;
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        context.set(CHARGE, new ChargeData((float) skill.stat(player, SkillStat.CHARGE_RATE, skill.getChargePerSecond(level))));
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final ChargeData charge = context.getOrNull(CHARGE);
        if (charge == null) {
            return InteractionResult.Success.ADVANCE;
        }
        if (charging(player, level)) {
            charge.tick();
            charge.tickSound(player);
            return new InteractionResult.Running(Long.MAX_VALUE);
        }
        context.remove(CHARGE);
        fire(player, level, charge.getCharge());
        return InteractionResult.Success.ADVANCE;
    }

    /** Whether the charge goes on this tick: the sword held, right click held, and the tick's energy paid. */
    private boolean charging(Player player, int level) {
        return skill.isHolding(player)
                && clients.search().online(player).getGamer().isHoldingRightClick()
                && energy.use(player, skill.getName(), (float) skill.stat(player, SkillStat.ENERGY, skill.getEnergy(level)) / 20, true);
    }

    /** Fires the beam at {@code charge} (0 to 1), restarting the cooldown. */
    void fire(@NotNull Player player, int level, float charge) {
        cooldowns.removeCooldown(player, skill.getName(), true);
        costs.startCooldown(player, skill, level);

        final double range = skill.stat(player, SkillStat.RANGE, skill.getRange(level));
        final Vector direction = player.getEyeLocation().getDirection();
        final Location start = player.getEyeLocation().add(direction);

        float xDelta = 0;
        while (xDelta < range) {
            xDelta += 0.2f;
            final Location point = start.clone().add(direction.clone().multiply(xDelta));
            final Block block = point.getBlock();
            final BoundingBox hitbox = BoundingBox.of(point, 0.5, 0.5, 0.5);
            final List<LivingEntity> nearby = UtilEntity.getNearbyEnemies(player, point, skill.getCollisionRadius());
            final boolean collideEnt = !nearby.isEmpty();
            final boolean collideBlock = BlockKinds.solid(block) && BlockShapes.doesBoundingBoxCollide(hitbox, block);

            if (block.getBlockData() instanceof Openable openable && !openable.isOpen()) {
                return;
            }

            if (collideEnt || collideBlock) {
                impact(player, point, level, charge);
                return;
            }

            Particle.FIREWORK.builder().speed(0).location(point).receivers(60, true).spawn();
        }

        impact(player, start.add(direction.clone().multiply(range)), level, charge);
    }

    private void impact(Player player, Location point, int level, float charge) {
        Particle.EXPLOSION.builder().location(point).receivers(60, true).speed(0).spawn();
        final Firework firework = point.getWorld().spawn(point, Firework.class);
        final FireworkMeta meta = firework.getFireworkMeta();
        meta.clearEffects();
        meta.setPower(1);
        meta.addEffect(FireworkEffect.builder()
                .withColor(Color.WHITE)
                .flicker(false)
                .trail(false)
                .with(FireworkEffect.Type.BURST)
                .build());
        firework.setFireworkMeta(meta);
        firework.getPersistentDataContainer().set(CoreNamespaceKeys.NO_DAMAGE, PersistentDataType.BOOLEAN, true);
        firework.detonate(); // Triggers an EntityDamageEvent, not an EntityDamageByEntityEvent

        final double damage = skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level)) * charge;
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getExplosionRadius());
        for (LivingEntity enemy : UtilEntity.getNearbyEnemies(player, point, radius)) {
            if (enemy.hasLineOfSight(point)) {
                damageEventProcessor.processDamageEvent(new DamageEvent(enemy,
                        player,
                        null,
                        new SkillDamageCause(skill).withKnockback(true),
                        damage,
                        skill.getName()));
            }
        }

        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.mage.static-lazer.fired",
                skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_VILLAGER_CURE, 0.5f + player.getExp(), 1.75f - charge);
    }
}
