package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.condition.ConditionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilSound;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Unstoppable Force, a channel on right click with an axe: while the knight holds right click and has the energy, they
 * charge forward over full blocks, knocking aside the enemies they run into, and nothing slows, stuns or silences them.
 * It has no cooldown while charging: the cooldown starts when the charge ends.
 * <p>
 * The listener kept the charging players in {@code ChannelSkill}'s set, moved them in an updater, played a sound in a
 * second one and stopped their melee hits in a damage handler at {@code HIGH}. Here the charge is a running execution
 * that moves the knight each tick, {@link ChannelInterrupts} ends it as {@code ChannelSkill}'s listeners did, and the
 * melee stop is a background interaction on damage dealt at {@code HIGH}. The charge clean-up (no-jump and the step
 * height) runs however the charge ends; the cooldown only when it ends as the updater ended it.
 * <p>
 * <b>Why this is still a listener.</b> While charging, slowness and levitation potions and stun, silence and slowness
 * effects are refused. Receiving an effect is not an input core has, so those two handlers stay, reading whether the
 * charge runs from {@link RunningSkills}.
 */
@Singleton
public class UnstoppableForceInteraction extends SkillInteraction<UnstoppableForce> implements Listener {

    /** The charge lasts until the knight lets go or runs out of energy. */
    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    private static final double DEFAULT_STEP_HEIGHT = 0.6;

    /** Set when the charge ended as the listener's updater ended it, which is when the cooldown starts. */
    private static final ChainKey<Boolean> FINISHED = ChainKey.ofBoolean("unstoppable_force.finished");

    private final ClientManager clients;
    private final EnergyService energy;
    private final EffectManager effects;
    private final CooldownManager cooldowns;
    private final RunningSkills running;
    private final DamageEventProcessor damageEventProcessor;
    private final List<SkillInteraction<UnstoppableForce>> background;

    @Inject
    UnstoppableForceInteraction(UnstoppableForce skill, SkillLevelService levels, SkillCosts costs,
                                ChannelInterrupts interrupts, ClientManager clients, EnergyService energy,
                                EffectManager effects, CooldownManager cooldowns, RunningSkills running,
                                DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.energy = energy;
        this.effects = effects;
        this.cooldowns = cooldowns;
        this.running = running;
        this.damageEventProcessor = damageEventProcessor;
        this.background = List.of(new MeleeWhileCharging());
        // What canUse checked: a click without the axe in hand does nothing
        addStartCondition((actor, context) -> actor.getEntity() instanceof Player player && skill.isHolding(player)
                ? ConditionResult.success() : ConditionResult.fail());
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    public @NotNull List<SkillInteraction<UnstoppableForce>> getBackground() {
        return background;
    }

    /** It has no cooldown while it can be charged again, so a knight on cooldown is told and pays nothing. */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        if (!cooldowns.hasCooldown(player, skill.getName())) {
            return null;
        }
        UtilMessage.message(player, "core.prefix.cooldown", "champions.skill.cooldown",
                skill.getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)),
                Component.text(String.valueOf(Math.max(0, cooldowns.getAbilityRecharge(player, skill.getName()).getRemaining())), NamedTextColor.GREEN));
        return new InteractionResult.Fail(InteractionResult.FailReason.COOLDOWN);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        applyStepHeight(player);
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (!clients.search().online(player).getGamer().isHoldingRightClick()) {
            context.set(FINISHED, true);
            return InteractionResult.Success.ADVANCE;
        }

        // As in the listener, a charge that stops for any other reason still moves on the tick it stops
        final boolean stop = !energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)
                || !skill.isHolding(player);

        if (Footing.isGrounded(player)) {
            effects.addEffect(player, EffectTypes.NO_JUMP, skill.getName(), 1, 100, true);

            final Location newLocation = UtilPlayer.getMidpoint(player).clone();
            final double lookY = player.getLocation().getDirection().getY();

            // Keep forward speed pitch-independent while applying a downward Y cap to avoid bounce.
            VelocityData velocityData = new VelocityData(player.getLocation().getDirection().clone().setY(0.0D), 0.5, false, 0.0, lookY, -0.08D, false);
            UtilVelocity.velocity(player, null, velocityData);

            final Optional<LivingEntity> hit = UtilEntity.interpolateCollision(newLocation,
                            newLocation.clone().add(velocityData.getVector()),
                            (float) skill.getHitboxExpansion(),
                            ent -> UtilEntity.IS_ENEMY.test(player, ent))
                    .map(RayTraceResult::getHitEntity).map(LivingEntity.class::cast);

            if (hit.isPresent()) {
                final LivingEntity target = hit.get();
                final DamageEvent cde = new DamageEvent(target, player, player, new SkillDamageCause(skill),
                        skill.getDamage(level), skill.getName());
                damageEventProcessor.processDamageEvent(cde);
                if (!cde.isCancelled()) {
                    VelocityData targetVelocityData = new VelocityData(player.getLocation().getDirection(), 2, true, 0.4, 0.4, 0.4, true);
                    UtilVelocity.velocity(target, player, targetVelocityData, VelocityType.KNOCKBACK_CUSTOM);
                    player.getWorld().playSound(target.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 0.5f, 0.9f);
                }
            }

            if (Bukkit.getCurrentTick() % 2 == 0) { // the listener's sound loop ran every 100 ms
                UtilSound.playSound(player.getWorld(), player, Sound.ENTITY_PLAYER_SMALL_FALL, 0.5f, 0.7f);
            }
        }

        if (stop) {
            context.set(FINISHED, true);
            return InteractionResult.Success.ADVANCE;
        }
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
        if (context.remove(FINISHED).isPresent()) {
            cooldowns.use(player, skill.getName(), skill.stat(player, SkillStat.COOLDOWN, skill.getCooldown(level)),
                    true, true, false, skill.isHolding(player) && (skill.getType() == SkillType.AXE));
        }
        effects.removeEffect(player, EffectTypes.NO_JUMP, skill.getName());
        removeStepHeight(player);
    }

    private void applyStepHeight(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.STEP_HEIGHT);
        if (attribute != null && attribute.getModifier(skill.getStepHeightKey()) == null) {
            double addition = 1.0 - DEFAULT_STEP_HEIGHT;
            attribute.addTransientModifier(new AttributeModifier(skill.getStepHeightKey(), addition, AttributeModifier.Operation.ADD_NUMBER));
        }
    }

    private void removeStepHeight(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.STEP_HEIGHT);
        if (attribute != null) {
            attribute.removeModifier(skill.getStepHeightKey());
        }
    }

    private boolean charging(@NotNull LivingEntity entity) {
        return entity instanceof Player player && running.find(player, skill).isPresent();
    }

    /** The shield shows while the charge is ready, as it did. */
    @Override
    public @Nullable ItemStack idleBlockingItem(@NotNull Player player) {
        return cooldowns.hasCooldown(player, skill.getName()) ? null : ItemStack.of(Material.SHIELD);
    }

    @Override
    public @Nullable ItemStack blockingItem(@NotNull Player player, @NotNull InteractionContext context) {
        return idleBlockingItem(player);
    }

    /** No slowness or levitation potions while charging (see the class comment for why this is a listener). */
    @EventHandler
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!charging(player)) return;

        var effect = event.getNewEffect();
        if (effect == null) return;

        if (effect.getType() == PotionEffectType.SLOWNESS || effect.getType() == PotionEffectType.LEVITATION) {
            event.setCancelled(true);
        }
    }

    /** No stun, silence or slowness while charging (see the class comment for why this is a listener). */
    @EventHandler
    public void onNegativeEffect(EffectReceiveEvent event) {
        if (!charging(event.getTarget())) return;
        if (event.getEffect().getEffectType() == EffectTypes.STUN
                || event.getEffect().getEffectType() == EffectTypes.SILENCE
                || event.getEffect().getEffectType() == EffectTypes.SLOWNESS) {
            event.setCancelled(true);
        }
    }

    /** A charging knight's own melee hits do nothing. */
    private final class MeleeWhileCharging extends SkillInteraction<UnstoppableForce> {

        private MeleeWhileCharging() {
            super(UnstoppableForceInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH,
                    UnstoppableForceInteraction.this.levels, UnstoppableForceInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event == null || !charging(player)) {
                return InteractionResult.Success.ADVANCE;
            }
            if (event.getCause() instanceof SkillDamageCause skillDamageCause && skillDamageCause.getSkill() == skill) {
                return InteractionResult.Success.ADVANCE;
            }
            if (event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
                event.cancel("Skill " + skill.getName());
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
