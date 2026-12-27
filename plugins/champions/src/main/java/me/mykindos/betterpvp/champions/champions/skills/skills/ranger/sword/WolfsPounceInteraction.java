package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * Wolfs Pounce, a charge on right click with a sword: while the ranger holds right click on the ground the pounce
 * charges; letting go leaps them forward, further the more it charged, and the first enemy they collide with in the
 * air is hurt and slowed, by more the more it charged. Taking damage while charging loses the charge.
 * <p>
 * The listener charged in {@code ChargeSkill}'s map from an updater and tracked the leap in a second map checked by
 * another. Here the charge is a running execution with its {@link ChargeData} under {@link #CHARGE}, where the action
 * bar reads it; {@link ChannelInterrupts} end it as {@code ChannelSkill}'s listeners did. The leap is kept in the actor
 * scope and its collision checked by a background interaction on the tick input; losing the charge is one on damage
 * taken at {@code NORMAL}. The cooldown starts on the click and again on the leap, as before. Damage goes through the
 * stat lookup.
 */
@Singleton
public class WolfsPounceInteraction extends SkillInteraction<WolfsPounce> {

    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    /** The ranger's leap, from letting go until they hit someone or have been on the ground a moment. */
    static final ActorKey<Pounce> POUNCE = ActorKey.of("wolfs-pounce:pounce");

    private final ClientManager clients;
    private final RunningSkills running;
    private final CooldownManager cooldowns;
    private final EffectManager effects;
    private final DamageEventProcessor damage;
    private final ActorStateStore state;
    private final List<SkillInteraction<WolfsPounce>> background;

    @Inject
    WolfsPounceInteraction(WolfsPounce skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                           ClientManager clients, RunningSkills running, CooldownManager cooldowns,
                           EffectManager effects, DamageEventProcessor damage, ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.running = running;
        this.cooldowns = cooldowns;
        this.effects = effects;
        this.damage = damage;
        this.state = state;
        this.background = List.of(
                new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs,
                        (player, level, context) -> fly(player, System.currentTimeMillis())),
                new RangerHandler<>(skill, EarlyDamageInputs.DAMAGE_TAKEN_NORMAL, levels, costs,
                        (player, level, context) -> interrupt(player)));
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    public @NotNull List<SkillInteraction<WolfsPounce>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        context.set(CHARGE, new ChargeData((float) skill.stat(player, SkillStat.CHARGE_RATE, skill.getChargePerSecond(level))));
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final ChargeData charge = context.getOrNull(CHARGE);
        if (charge == null) {
            return InteractionResult.Success.ADVANCE;
        }
        if (!(skill.isHolding(player) && clients.search().online(player).getGamer().isHoldingRightClick())) {
            pounce(player, level, charge);
            return InteractionResult.Success.ADVANCE;
        }
        if (!Footing.isGrounded(player, 2)) {
            if (charge.canSendMessage()) {
                UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ranger.wolfs-pounce.air",
                        skill.getDisplayName().color(NamedTextColor.GREEN));
                charge.messageSent();
            }
            return new InteractionResult.Running(UNTIL_STOPPED);
        }
        charge.tick();
        charge.tickSound(player);
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    /** Leaps forward with the charge, and restarts the cooldown. */
    void pounce(@NotNull Player player, int level, @NotNull ChargeData chargeData) {
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.used",
                skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));

        final double charge = chargeData.getCharge();
        final double strength = 0.4 + (1.4 * charge);
        UtilVelocity.velocity(player, null, new VelocityData(player.getLocation().getDirection(), strength, false,
                0.0, 0.2, 0.4 + (0.9 * charge), true));

        state.set(player.getUniqueId(), POUNCE, new Pounce(chargeData, level, player.getLocation()));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WOLF_AMBIENT, 1f, 0.8f + (1.2f * (float) charge));

        cooldowns.removeCooldown(player, skill.getName(), true);
        costs.startCooldown(player, skill, level);
    }

    /** Taking damage while charging loses the charge. */
    void interrupt(@NotNull Player player) {
        final ChargeData charge = running.charge(player, skill);
        if (charge == null) {
            return;
        }
        charge.setCharge(0);
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.ranger.wolfs-pounce.interrupted",
                skill.getDisplayName().color(NamedTextColor.GREEN));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WOLF_WHINE, 0.6f, 1.2f);
    }

    /** Each tick of the leap: its particles, and a collision with the first enemy in the way. */
    void fly(@NotNull Player player, long now) {
        final Pounce pounce = state.get(player.getUniqueId(), POUNCE).orElse(null);
        if (pounce == null) {
            return;
        }
        // Grounded for more than 250 ms, the leap is over
        if (pounce.groundTime == -1 && (Footing.isGrounded(player) || Footing.isInLiquid(player))) {
            pounce.groundTime = now;
        } else if (pounce.groundTime != -1 && UtilTime.elapsed(pounce.groundTime, 250)) {
            state.remove(player.getUniqueId(), POUNCE);
            return;
        }

        final Location playerLoc = player.getLocation();
        Particle.CRIT.builder()
                .count(3)
                .speed(0)
                .offset(0.6, 0.6, 0.6)
                .location(playerLoc)
                .receivers(60)
                .spawn();

        final Location midBody = playerLoc.clone().add(0, player.getHeight() / 2, 0);
        final Optional<LivingEntity> hit = UtilEntity.getNearbyEnemies(player, midBody, 1.5).stream().findFirst()
                .or(() -> UtilEntity.interpolateCollision(pounce.lastLocation, playerLoc, 0.6f,
                                ent -> UtilEntity.IS_ENEMY.test(player, ent))
                        .map(RayTraceResult::getHitEntity).map(LivingEntity.class::cast));
        if (hit.isEmpty()) {
            pounce.lastLocation = playerLoc;
            return;
        }
        state.remove(player.getUniqueId(), POUNCE);
        collide(player, hit.get(), pounce);
    }

    private void collide(@NotNull Player damager, @NotNull LivingEntity damagee, @NotNull Pounce pounce) {
        final int level = pounce.level;
        final double amount = skill.stat(damager, SkillStat.DAMAGE, skill.getDamage(level)) * pounce.data.getCharge();
        damage.processDamageEvent(new DamageEvent(damagee, damager, null, new SkillDamageCause(skill), amount,
                skill.getName()));
        effects.addEffect(damagee, damager, EffectTypes.SLOWNESS, skill.getSlowStrength(),
                (long) (skill.getSlowDuration(level) * 1000));

        final Component name = skill.getDisplayName().color(NamedTextColor.GREEN)
                .append(Component.text(" " + level, NamedTextColor.GREEN));
        UtilMessage.message(damager, skill.getClassType().getDisplayName(), "champions.skill.hit-target",
                Translations.keyOrText(damagee.getName()).color(NamedTextColor.YELLOW), name);
        UtilMessage.message(damagee, skill.getClassType().getDisplayName(), "champions.skill.hit-by",
                Component.text(damager.getName(), NamedTextColor.YELLOW), name);
        damager.getWorld().playSound(damager.getLocation(), Sound.ENTITY_WOLF_AMBIENT, 0.5f, 0.5f);
    }

    /** A leap in the air: its charge and level, where the ranger was last tick, and when they landed (or -1). */
    static final class Pounce {
        final ChargeData data;
        final int level;
        Location lastLocation;
        long groundTime = -1;

        Pounce(@NotNull ChargeData data, int level, @NotNull Location lastLocation) {
            this.data = data;
            this.level = level;
            this.lastLocation = lastLocation;
        }
    }
}
