package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Defensive Stance, a channel on right click with a sword: while the knight holds right click and has the energy,
 * melee hits from the front are blocked and the attacker is knocked back and hurt.
 * <p>
 * The listener kept the channelling players in {@code ChannelSkill}'s set, drained their energy in an updater and
 * blocked hits in a damage handler at {@code NORMAL}. Here the channel is a running execution that drains each tick,
 * {@link ChannelInterrupts} ends it as {@code ChannelSkill}'s listeners did, and the block is a background interaction
 * on damage taken at {@code NORMAL} that acts while the channel runs. The cooldown starts on the click, as before.
 * <p>
 * Phalanx (CLANS-305) guards the allies behind a channelling knight. Their hits are events about other entities, which
 * no input of the knight's carries, so this hears them as a listener and reads the knights who guard from
 * {@link #guard}, which only the override calls.
 */
@Singleton
public class DefensiveStanceInteraction extends SkillInteraction<DefensiveStance> implements Listener {

    /** The channel lasts until the knight lets go or runs out of energy. */
    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    private final ClientManager clients;
    private final EnergyService energy;
    private final RunningSkills running;
    private final DamageEventProcessor damageEventProcessor;
    private final List<SkillInteraction<DefensiveStance>> background;

    /** The knights whose stance guards the allies behind them (Phalanx), by knight. */
    private final Map<UUID, Guard> guards = new ConcurrentHashMap<>();

    /**
     * What a knight's Phalanx gives the allies behind them.
     *
     * @param reduction the share of damage taken off
     * @param range     how far behind the knight an ally can stand, in blocks
     */
    record Guard(double reduction, double range) {
    }

    @Inject
    DefensiveStanceInteraction(DefensiveStance skill, SkillLevelService levels, SkillCosts costs,
                               ChannelInterrupts interrupts, ClientManager clients, EnergyService energy,
                               RunningSkills running, DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.energy = energy;
        this.running = running;
        this.damageEventProcessor = damageEventProcessor;
        this.background = List.of(new Block());
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    public @NotNull List<SkillInteraction<DefensiveStance>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (!holdingRightClick(player)
                || !energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)
                || level <= 0
                || !skill.isHolding(player)) {
            return InteractionResult.Success.ADVANCE;
        }

        new SoundEffect(Sound.BLOCK_STONE_STEP, 1.0f, 1.0f).play(player.getEyeLocation());
        Particle.BLOCK.builder()
                .data(Material.STONE.createBlockData())
                .count(10)
                .location(player.getLocation().add(0, player.getHeight() / 2, 0))
                .offset(0.5, 0.25, 0.5)
                .allPlayers()
                .spawn();
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    private boolean holdingRightClick(Player player) {
        return clients.search().online(player).getGamer().isHoldingRightClick();
    }

    /** Blocks a hit from the front while the knight channels. */
    void block(Player player, int level, DamageEvent event) {
        if (skill.isBlocksMelee() && skill.isBlocksArrow()) {
            if (!(event.getBukkitCause() == DamageCause.ENTITY_ATTACK || event.getBukkitCause() != DamageCause.PROJECTILE)) return;
        } else if (skill.isBlocksMelee()) {
            if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        } else if (skill.isBlocksArrow()) {
            if (event.getBukkitCause() != DamageCause.PROJECTILE) return;
        } else return;

        if (running.find(player, skill).isEmpty()) return;
        if (!holdingRightClick(player)) return;
        if (event.getDamager() == null) return;

        Vector look = player.getLocation().getDirection();
        look.setY(0);
        look.normalize();

        Vector from = UtilVelocity.getTrajectory(player, event.getDamager());
        from.normalize();

        //frontal block angle is in total, divide in half to get side
        double threshold = 1 - Math.cos(Math.toRadians(skill.getFrontalBlockAngle(level) / 2));
        if (look.subtract(from).length() > threshold) {
            return;
        }

        event.getDamager().setVelocity(player.getEyeLocation().getDirection().add(new Vector(0, 0.5, 0)).multiply(1));

        DamageEvent damageEvent = new DamageEvent(event.getDamager(), player, null, new SkillDamageCause(skill), skill.getDamage(level), skill.getName());
        damageEventProcessor.processDamageEvent(damageEvent);
        event.addModifier(new SkillDamageModifier.Multiplier(skill, (1.0 - skill.getDamageReduction(level))));
        if (event.getDamage() <= 0) {
            event.cancel(skill.getName());
        }
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1.0F, 2.0F);
    }

    /** From now until {@link #unguard}, the allies behind the knight take {@code reduction} less damage. */
    void guard(@NotNull Player knight, double reduction, double range) {
        guards.put(knight.getUniqueId(), new Guard(reduction, range));
    }

    /** The knight no longer guards anyone. */
    void unguard(@NotNull Player knight) {
        guards.remove(knight.getUniqueId());
    }

    /** @return whether the knight is guarding */
    boolean guarding(@NotNull Player knight) {
        return guards.containsKey(knight.getUniqueId());
    }

    /**
     * @return whether {@code ally} stands behind {@code knight}: within {@code range} blocks, in the half-space
     * opposite the way the knight faces (looking up or down does not count)
     */
    static boolean behind(@NotNull Player knight, @NotNull LivingEntity ally, double range) {
        if (!knight.getWorld().equals(ally.getWorld())) return false;
        final Vector offset = ally.getLocation().toVector().subtract(knight.getLocation().toVector());
        if (offset.lengthSquared() > range * range) return false;
        final Vector facing = knight.getLocation().getDirection().setY(0);
        if (facing.lengthSquared() < 1e-6) return false;
        return offset.setY(0).dot(facing) < 0;
    }

    /** An ally behind a knight whose Phalanx is up takes less damage; the best guard counts, once. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAllyDamaged(DamageEvent event) {
        if (guards.isEmpty() || event.isCancelled()) return;
        final LivingEntity ally = event.getLivingDamagee();
        if (ally == null) return;
        double best = 0;
        for (Map.Entry<UUID, Guard> entry : guards.entrySet()) {
            final Player knight = Bukkit.getPlayer(entry.getKey());
            if (knight == null || knight.isDead() || knight.equals(ally)) continue;
            final Guard guard = entry.getValue();
            if (guard.reduction() <= best || !UtilEntity.isEntityFriendly(knight, ally)) continue;
            if (behind(knight, ally, guard.range())) {
                best = guard.reduction();
            }
        }
        if (best > 0) {
            event.addModifier(new SkillDamageModifier.Multiplier(skill, 1.0 - best));
        }
    }

    /** A knight who quits stops guarding. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        guards.remove(event.getPlayer().getUniqueId());
    }

    /** The channelling knight is hit. */
    private final class Block extends SkillInteraction<DefensiveStance> {

        private Block() {
            super(DefensiveStanceInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_NORMAL,
                    DefensiveStanceInteraction.this.levels, DefensiveStanceInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                block(player, level, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
