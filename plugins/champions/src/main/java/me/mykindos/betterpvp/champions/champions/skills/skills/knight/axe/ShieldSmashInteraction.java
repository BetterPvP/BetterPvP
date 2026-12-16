package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.click.events.RightClickEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Shield Smash, on right click with an axe: bash everything in front away, and bounce back off what was hit. The
 * listener skill's {@code activate}, unchanged. Its shield, shown whenever it is ready, is {@link #idleBlockingItem}.
 */
@Singleton
public class ShieldSmashInteraction extends SkillInteraction<ShieldSmash> {

    private final DamageEventProcessor damageEventProcessor;
    private final EffectManager effects;
    private final CooldownManager cooldowns;

    @Inject
    ShieldSmashInteraction(ShieldSmash skill, SkillLevelService levels, SkillCosts costs,
                           DamageEventProcessor damageEventProcessor, EffectManager effects, CooldownManager cooldowns) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.damageEventProcessor = damageEventProcessor;
        this.effects = effects;
        this.cooldowns = cooldowns;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        smash(player, level);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * The bash: knocks everything in front away and bounces the knight back off what was hit.
     *
     * @return the enemies knocked away (Bash watches them for a wall)
     */
    List<LivingEntity> smash(@NotNull Player player, int level) {
        final List<LivingEntity> knocked = new ArrayList<>();
        final Location bashLocation = player.getLocation().add(0, 0.8, 0);
        bashLocation.add(player.getLocation().getDirection().setY(0).normalize().multiply(1.5));

        // Visual Cues
        Collection<Player> receivers = player.getWorld().getNearbyPlayers(player.getLocation(), 60);
        Particle.CLOUD.builder().speed(0.05f).count(6).location(bashLocation).receivers(receivers).spawn();
        Particle.EXPLOSION.builder().speed(0).count(1).location(bashLocation).receivers(receivers).spawn();

        // Skill
        Vector direction = player.getLocation().getDirection();
        direction.setY(Math.max(0, direction.getY())); // Prevents downwards knockback

        final double strength = skill.getKnockbackMultiplier(level);
        final List<KeyValue<LivingEntity, EntityProperty>> bashed = UtilEntity.getNearbyEntities(player, bashLocation, skill.getRange(), EntityProperty.ALL);
        boolean hit = false;
        for (KeyValue<LivingEntity, EntityProperty> bashedEntry : bashed) {
            final LivingEntity ent = bashedEntry.getKey();

            if (!player.hasLineOfSight(ent.getLocation()) && !player.hasLineOfSight(ent.getEyeLocation())) {
                continue; // Skip entities not in line of sight
            }

            // Get angle from player to entity
            final double angle = Math.toDegrees(player.getLocation().getDirection()
                    .angle(player.getLocation().toVector().subtract(player.getLocation().toVector())));
            if (angle > skill.getFov() / 2) {
                continue; // Skip entities not in front of us
            }

            // Add velocity and damage
            hit = true;
            VelocityData velocityData = new VelocityData(direction, strength, false, 0, 0.3, 0.8 + 0.25, true);
            UtilVelocity.velocity(ent, player, velocityData, VelocityType.KNOCKBACK_CUSTOM);
            damageEventProcessor.processDamageEvent(new DamageEvent(ent, player, null,
                    new VanillaDamageCause(EntityDamageEvent.DamageCause.FALL), 0.0, skill.getName()));

            // Cancel fall damage if they're friendly
            if (bashedEntry.getValue() == EntityProperty.FRIENDLY && ent instanceof Player friendly) {
                effects.addEffect(friendly, EffectTypes.NO_FALL, 10_000);
            } else if (bashedEntry.getValue() != EntityProperty.FRIENDLY) {
                knocked.add(ent);
            }

            // Inform them
            UtilMessage.message(ent, "core.prefix.skill", "champions.skill.hit-by", Component.text(player.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
        }

        if (hit) { // entity hit
            final VelocityData data = new VelocityData(player.getLocation().getDirection().multiply(-1),
                    skill.getEntityKickbackMultiplier(level),
                    0,
                    1.0,
                    true);
            UtilVelocity.velocity(player, player, data);
        }

        if (!hit) {
            final RayTraceResult trace = player.rayTraceBlocks(skill.getRange());
            if (trace != null && trace.getHitBlock() != null) { // block hit
                final VelocityData data = new VelocityData(player.getLocation().getDirection().multiply(-1),
                        skill.getBlockKickbackMultiplier(level),
                        0,
                        1.0,
                        true);
                UtilVelocity.velocity(player, player, data);
                hit = true; // we hit a block
            }
        }

        // Result indicator
        if (hit) {
            player.getWorld().playSound(bashLocation, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 1f, 0.9f);
        } else {
            UtilMessage.message(player, "core.prefix.skill", "champions.skill.missed", skill.getDisplayName().color(NamedTextColor.GREEN));
        }
        return knocked;
    }

    /** A shield whenever the axe is held and Shield Smash is ready, as its {@code RightClickEvent} listener showed. */
    @Override
    public @Nullable ItemStack idleBlockingItem(@NotNull Player player) {
        if (skill.hasSkill(player) && !cooldowns.hasCooldown(player, skill.getName()) && skill.isHolding(player)) {
            return ItemStack.of(Material.SHIELD);
        }
        return null;
    }
}
