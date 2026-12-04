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
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Defensive Stance, a channel on right click with a sword: while the knight holds right click and has the energy,
 * melee hits from the front are blocked and the attacker is knocked back and hurt.
 * <p>
 * The listener kept the channelling players in {@code ChannelSkill}'s set, drained their energy in an updater and
 * blocked hits in a damage handler at {@code NORMAL}. Here the channel is a running execution that drains each tick,
 * {@link ChannelInterrupts} ends it as {@code ChannelSkill}'s listeners did, and the block is a background interaction
 * on damage taken at {@code NORMAL} that acts while the channel runs. The cooldown starts on the click, as before.
 */
@Singleton
public class DefensiveStanceInteraction extends SkillInteraction<DefensiveStance> {

    /** The channel lasts until the knight lets go or runs out of energy. */
    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    private final ClientManager clients;
    private final EnergyService energy;
    private final RunningSkills running;
    private final DamageEventProcessor damageEventProcessor;
    private final List<SkillInteraction<DefensiveStance>> background;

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
