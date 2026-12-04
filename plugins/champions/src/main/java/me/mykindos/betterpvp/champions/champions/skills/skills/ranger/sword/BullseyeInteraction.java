package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.data.BullsEyeData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Bulls Eye, on right click with a sword: while the ranger holds right click with the sword they focus on the entity
 * they look at, more the longer they keep it in their sights. Their arrows then curve towards it, from further the
 * more focused they are, and the first to hit it deals bonus damage and starts the cooldown.
 * <p>
 * The focus is kept in the actor scope (kept through death, as the listener's map was). Focusing is a background
 * interaction on the tick input; the curve one on the bow shot, which reaches every chain; the bonus one on damage
 * dealt at {@code LOW}, where the listener ran. While focusing the cooldown is lifted, as before, and it starts again
 * on the hit. The bonus damage goes through the stat lookup.
 */
@Singleton
public class BullseyeInteraction extends SkillInteraction<Bullseye> {

    /** How far off their sights the target may be for the focus to grow, in degrees. */
    private static final int FOCUS_ANGLE = 10;

    private final Champions champions;
    private final ClientManager clients;
    private final CooldownManager cooldowns;
    private final ActorStateStore state;
    private final List<SkillInteraction<Bullseye>> background;

    @Inject
    BullseyeInteraction(Bullseye skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                        ClientManager clients, CooldownManager cooldowns, ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.clients = clients;
        this.cooldowns = cooldowns;
        this.state = state;
        this.background = List.of(
                new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs, (player, level, context) -> focus(player)),
                new RangerHandler<>(skill, InteractionInputs.BOW_SHOOT, levels, costs, (player, level, context) -> {
                    final EntityShootBowEvent event = context.getOrNull(InputMeta.BOW_SHOOT_EVENT);
                    if (event != null) {
                        curve(player, level, event.getProjectile());
                    }
                }),
                new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_DEALT_LOW, levels, costs, (player, level, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        hit(player, level, event);
                    }
                }));
    }

    @Override
    public @NotNull List<SkillInteraction<Bullseye>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        state.set(player.getUniqueId(), Bullseye.FOCUS,
                new BullsEyeData(player, new ChargeData((float) (0.01)), null, null, null));
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * Each tick: the focus's particles, and while the ranger holds right click with the sword, more focus on what
     * they look at.
     */
    void focus(@NotNull Player player) {
        final BullsEyeData data = state.get(player.getUniqueId(), Bullseye.FOCUS).orElse(null);
        if (data == null) {
            return;
        }
        final Gamer gamer = clients.search().online(player).getGamer();
        final boolean aiming = skill.isHolding(player) && gamer.isHoldingRightClick();
        if (data.getTargetFocused() != null && data.getTarget().isValid()
                && (player.getInventory().getItemInMainHand().getType().equals(Material.BOW) || aiming)) {
            data.spawnFocusingParticles();
        }
        if (!aiming) {
            return;
        }
        data.getCasterCharge().tick();
        cooldowns.removeCooldown(player, skill.getName(), true);

        final RayTraceResult result = player.rayTraceEntities(64);
        if (result != null && result.getHitEntity() instanceof LivingEntity target && !data.hasTarget()) {
            data.setTarget(target);
            data.setTargetFocused(new ChargeData((float) (0.5)));
            grow(player, data);
        }
        if (data.getTarget() == null || data.getTargetFocused() == null) {
            return;
        }
        final Vector toTarget = data.getTarget().getLocation().toVector().subtract(player.getLocation().toVector()).normalize();
        final Vector looking = player.getLocation().getDirection().normalize();
        if (Math.toDegrees(Math.acos(looking.dot(toTarget))) <= FOCUS_ANGLE) {
            grow(player, data);
        }
    }

    private void grow(@NotNull Player player, @NotNull BullsEyeData data) {
        data.getTargetFocused().tick();
        data.getTargetFocused().tickSound(player);
        data.updateColor();
    }

    /** An arrow the ranger shoots while focused curves towards the target once it is close enough. */
    void curve(@NotNull Player player, int level, @NotNull Entity projectile) {
        final BullsEyeData data = state.get(player.getUniqueId(), Bullseye.FOCUS).orElse(null);
        if (data == null || data.getTarget() == null || data.getTargetFocused() == null
                || !(projectile instanceof Arrow arrow)) {
            return;
        }
        new BukkitRunnable() {
            @Override
            public void run() {
                final LivingEntity target = data.getTarget();
                if (!arrow.isValid() || target == null || !target.isValid()) {
                    this.cancel();
                    return;
                }
                final double reach = (skill.getCurveDistance(level) * data.getTargetFocused().getCharge())
                        + skill.getBonusCurveDistance(level);
                if (arrow.getLocation().getNearbyLivingEntities(reach).contains(target)) {
                    new ParticleBuilder(Particle.DUST)
                            .location(arrow.getLocation())
                            .count(1)
                            .offset(0.1, 0.1, 0.1)
                            .speed(0)
                            .receivers(60)
                            .data(new Particle.DustOptions(data.getColor(), 1))
                            .spawn();
                    final Vector direction = target.getLocation().add(0, target.getHeight() / 2, 0).toVector()
                            .subtract(arrow.getLocation().toVector()).normalize();
                    arrow.setVelocity(direction);
                }
            }
        }.runTaskTimer(champions, 0, 2);
    }

    /** The ranger's arrow hit the focused target: the bonus damage, the focus is spent, and the cooldown starts. */
    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (!(event.getProjectile() instanceof Arrow) || !event.isDamageeLiving()) {
            return;
        }
        final BullsEyeData data = state.get(player.getUniqueId(), Bullseye.FOCUS).orElse(null);
        final LivingEntity damagee = event.getLivingDamagee();
        if (data == null || damagee != data.getTarget()) {
            return;
        }
        state.remove(player.getUniqueId(), Bullseye.FOCUS);
        event.addModifier(new SkillDamageModifier.Flat(skill, skill.stat(player, SkillStat.DAMAGE, skill.getBonusDamage(level))));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_VILLAGER_WORK_FLETCHER, 2f, 1.2f);
        UtilMessage.message(damagee, skill.getName(), "champions.skill.hit-by",
                Component.text(player.getName(), NamedTextColor.GREEN), skill.getDisplayName().color(NamedTextColor.GREEN));
        cooldowns.removeCooldown(player, skill.getName(), true);
        costs.startCooldown(player, skill, level);
    }
}
