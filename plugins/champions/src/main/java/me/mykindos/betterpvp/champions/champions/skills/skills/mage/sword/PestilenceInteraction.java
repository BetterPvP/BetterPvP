package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileVolley;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.data.PestilenceProjectile;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Pestilence, a charged channel on right click with a sword: while the mage keeps their hand raised with the sword
 * and has the energy, it charges; once they let go (or run dry) it sends out a cloud, faster the more it was charged,
 * that weakens each enemy it touches and turns towards the nearest one in range it hasn't touched yet.
 * <p>
 * The listener kept the charge and the cloud in maps ticked by one updater, and lost the charge on the channel
 * interrupts. Here one running execution holds the charge ({@link #CHARGE}, which the charge bar reads), dropped
 * unfired by {@link ChannelInterrupts}; the cloud is one of the mage's {@link SkillProjectiles}, and a new cloud
 * replaces the old one as before. The cooldown starts on the click and starts again on the throw.
 * <p>
 * <b>Shared projectile path.</b> The throw is a {@link ProjectileVolley} with the use's change to its modifiers, kept
 * from the click ({@link #fire}): Multishot sends several clouds, which share the enemies they have weakened, and
 * Chain weakens further enemies from the first one a cloud touches. A cloud already passes through every enemy it
 * touches, so Pierce adds nothing ({@link #piercesEveryTarget}). The weakness's duration and the cloud's turning
 * radius go through the stat lookup.
 */
@Singleton
public class PestilenceInteraction extends ProjectileSkillInteraction<Pestilence, PestilenceProjectile> {

    /** The use's change to its modifiers, kept from the click to the throw. */
    static final ChainKey<UnaryOperator<ProjectileModifiers>> CHANGE = ChainKey.of("pestilence.change");

    private final EnergyService energy;
    private final CooldownManager cooldowns;
    private final EffectManager effects;
    private final SkillProjectiles projectiles;

    @Inject
    PestilenceInteraction(Pestilence skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                          EnergyService energy, CooldownManager cooldowns, EffectManager effects,
                          SkillProjectiles projectiles) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.energy = energy;
        this.cooldowns = cooldowns;
        this.effects = effects;
        this.projectiles = projectiles;
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    /**
     * Starts charging; the clouds are sent with {@code change} on letting go.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        context.set(CHANGE, change);
        context.set(CHARGE, new ChargeData((float) skill.stat(player, SkillStat.CHARGE_RATE, skill.getChargePerSecond(level))));
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final ChargeData charge = context.getOrNull(CHARGE);
        if (charge == null) {
            return InteractionResult.Success.ADVANCE;
        }
        if (skill.isHolding(player) && player.isHandRaised()
                && energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)) {
            charge.tickSound(player);
            charge.tick();
            return new InteractionResult.Running(Long.MAX_VALUE);
        }
        context.remove(CHARGE);
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.used",
                skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        release(player, level, charge.getCharge(), context.getOrDefault(CHANGE, UnaryOperator.identity()));
        return InteractionResult.Success.ADVANCE;
    }

    @Override
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
        context.remove(CHARGE);
    }

    /** Sends the clouds at the charge the mage let go at, replacing any cloud still out, and restarts the cooldown. */
    void release(@NotNull Player player, int level, float charge, @NotNull UnaryOperator<ProjectileModifiers> change) {
        new SoundEffect(Sound.ENTITY_BREEZE_WIND_BURST, 1.0f, 0.7F).play(player.getEyeLocation());
        projectiles.discard(player, skill);
        final ProjectileModifiers modifiers = change.apply(modifiers(player, level));
        ProjectileVolley.fire((caster, lvl, direction, mods) -> send(caster, lvl, direction, mods, charge),
                player, level, aim(player), modifiers);

        cooldowns.removeCooldown(player, skill.getName(), true);
        costs.startCooldown(player, skill, level);
    }

    /**
     * One cloud at no charge's speed. A use sends its clouds on letting go, at the charge reached ({@link #release}).
     */
    @Override
    public @Nullable PestilenceProjectile launch(@NotNull Player player, int level, @NotNull Vector direction,
                                                 @NotNull ProjectileModifiers modifiers) {
        return send(player, level, direction, modifiers, 0f);
    }

    /**
     * A cloud already passes through every enemy it touches.
     */
    @Override
    public boolean piercesEveryTarget() {
        return true;
    }

    @NotNull PestilenceProjectile send(@NotNull Player player, int level, @NotNull Vector direction,
                                       @NotNull ProjectileModifiers modifiers, float charge) {
        final double weakness = skill.stat(player, SkillStat.DURATION, skill.getWeaknessDuration(level));
        final Set<UUID> hits = modifiers.hitSet();
        final boolean[] chained = {false};
        final PestilenceProjectile projectile = new PestilenceProjectile(
                player,
                skill.getHitboxSize(),
                player.getEyeLocation().add(direction.clone().normalize()),
                (long) (skill.getExpirySeconds() * 1000),
                effects,
                skill.stat(player, SkillStat.RADIUS, skill.getRadius(level)),
                weakness,
                skill.getWeaknessLevel(level),
                hits,
                touched -> {
                    if (!chained[0] && modifiers.chains() > 0) {
                        chained[0] = true;
                        ProjectileChain.jump(player, touched, 0, modifiers, hits,
                                (next, ignored) -> weaken(player, next, level, weakness));
                    }
                });
        final double speed = Math.max(skill.getSpeed(level) * 0.1, skill.getSpeed(level) * charge);
        projectile.redirect(direction.clone().normalize().multiply(speed));
        projectiles.track(player, skill, projectile);
        return projectile;
    }

    private void weaken(Player player, LivingEntity target, int level, double duration) {
        effects.addEffect(target, player, EffectTypes.WEAKNESS, skill.getName(), skill.getWeaknessLevel(level),
                (long) (duration * 1000));
    }
}
