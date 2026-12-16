package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.data.CustomDataType;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Bat;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * Swarm, a channel on right click with a sword: each tick the mage holds right click with the sword and has the
 * energy, a bat flies out where they look. Every other tick each bat flutters on along the line it was sent and hurts
 * and knocks back the enemies it touches, and is spent; a player it touches is also shocked, at most once every half
 * second whoever's bats they are. Bats last the lifespan.
 * <p>
 * The listener kept the channelling players in {@code ChannelSkill}'s set, the bats in a map and the players' bat
 * cooldown in another, ticked by three updaters. Here the channel is a running execution ended by
 * {@link ChannelInterrupts} as before, each bat is one of the mage's {@link SkillProjectiles} (so the bats go when the
 * mage dies or quits), and the half-second shock cooldown is state of the player hit in the {@link ActorStateStore}.
 * The damage goes through the stat lookup.
 */
@Singleton
public class SwarmInteraction extends SkillInteraction<Swarm> {

    /** Set on a player a bat touched, for as long as bats can't touch them again. */
    static final ActorKey<Boolean> BAT_HIT = ActorKey.of("swarm:bat_hit");

    /** How long a player is spared after a bat touches them. */
    static final Duration BAT_HIT_COOLDOWN = Duration.ofMillis(500);

    private final ClientManager clients;
    private final EnergyService energy;
    private final EffectManager effects;
    private final DamageEventProcessor damageEventProcessor;
    private final SkillProjectiles projectiles;
    private final ActorStateStore state;

    @Inject
    SwarmInteraction(Swarm skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                     ClientManager clients, EnergyService energy, EffectManager effects,
                     DamageEventProcessor damageEventProcessor, SkillProjectiles projectiles, ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.energy = energy;
        this.effects = effects;
        this.damageEventProcessor = damageEventProcessor;
        this.projectiles = projectiles;
        this.state = state;
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (!clients.search().online(player).getGamer().isHoldingRightClick()
                || !energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)
                || !skill.isHolding(player)) {
            return InteractionResult.Success.ADVANCE;
        }
        sendBat(player, level);
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    /** One bat out of the mage, the way they look. */
    @NotNull BatFlight sendBat(@NotNull Player player, int level) {
        final Bat bat = player.getWorld().spawn(player.getLocation().add(0, 0.5, 0), Bat.class);
        bat.setHealth(1);
        bat.getPersistentDataContainer().set(CoreNamespaceKeys.PLAYER_SPAWNED, CustomDataType.UUID, player.getUniqueId());
        bat.setVelocity(player.getLocation().getDirection().multiply(2));
        final BatFlight flight = new BatFlight(player, bat, level, player.getLocation());
        projectiles.track(player, skill, flight);
        return flight;
    }

    /** The bat flutters on and touches whichever enemies it reaches. */
    void flutter(@NotNull BatFlight flight) {
        final Player player = flight.caster;
        final Bat bat = flight.bat;
        // A spent bat stays listed until it is finished, but must not hit again
        if (!bat.isValid()) return;
        final Vector rand = new Vector((Math.random() - 0.5D) / 3.0D, (Math.random() - 0.5D) / 3.0D, (Math.random() - 0.5D) / 3.0D);
        bat.setVelocity(flight.sent.getDirection().clone().multiply(0.5D).add(rand));

        for (var data : UtilEntity.getNearbyEntities(player, bat.getLocation(), 3, EntityProperty.ENEMY)) {
            final LivingEntity other = data.get();
            if (other instanceof Bat || !Swarm.hitPlayer(bat.getLocation(), other)) {
                continue;
            }

            if (other instanceof Player) {
                if (state.get(other.getUniqueId(), BAT_HIT).isPresent()) {
                    continue;
                }
                state.set(other.getUniqueId(), BAT_HIT, true, BAT_HIT_COOLDOWN);
                effects.addEffect(other, EffectTypes.SHOCK, 800L);
            }

            final DamageEvent event = new DamageEvent(other,
                    player,
                    null,
                    new SkillDamageCause(skill).withBukkitCause(PROJECTILE),
                    skill.stat(player, SkillStat.DAMAGE, skill.getBatDamage()),
                    skill.getName());
            damageEventProcessor.processDamageEvent(event);

            if (!event.isCancelled()) {
                final Vector vector = bat.getLocation().getDirection();
                final VelocityData velocityData = new VelocityData(vector, 0.4d, 0.2d, 7.5d, true);
                UtilVelocity.velocity(other, player, velocityData);
                bat.getWorld().playSound(bat.getLocation(), Sound.ENTITY_BAT_HURT, 0.1F, 0.7F);
            }

            bat.remove();
            break;
        }
    }

    /** One bat of the mage's, ticked by {@link SkillProjectiles}: it flutters every other tick until its time is up. */
    final class BatFlight implements SkillProjectile {

        private final Player caster;
        private final Bat bat;
        private final int level;
        private final Location sent;
        private final long spawned = System.currentTimeMillis();
        private int ticks;

        private BatFlight(Player caster, Bat bat, int level, Location sent) {
            this.caster = caster;
            this.bat = bat;
            this.level = level;
            this.sent = sent;
        }

        /** @return the bat */
        @NotNull Bat getBat() {
            return bat;
        }

        @Override
        public void tick() {
            if (ticks++ % 2 == 0) {
                flutter(this);
            }
        }

        @Override
        public boolean isFinished() {
            return bat.isDead() || !bat.isValid()
                    || UtilTime.elapsed(spawned, (long) (skill.getBatLifespan() * 1000));
        }

        @Override
        public void finish() {
            bat.remove();
        }

        @Override
        public void discard() {
            bat.remove();
        }
    }
}
