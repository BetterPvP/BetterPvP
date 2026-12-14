package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Battle Taunt, held on right click with a sword: a channel that drains energy and pulls the enemies along the brute's
 * line of sight toward them. It ends when the brute lets go, runs out of energy, puts the sword away or is in liquid,
 * and on the channel interrupts (silence, stun, levitation, water).
 * <p>
 * The listener skill kept the channelling players in a set ticked by an updater, and lost them on death, quit and the
 * interrupts through {@code ChannelSkill}'s listeners. Here the channel is one {@code Running} execution with
 * {@link ChannelInterrupts} as sustain conditions. The listener skill left a player who let go in its set doing
 * nothing until their next click started it again; here letting go ends the channel and the next click starts a new
 * one, which plays the same.
 */
@Singleton
public class BattleTauntInteraction extends SkillInteraction<BattleTaunt> {

    /** The channel lasts until the brute lets go or runs out of energy. */
    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    private final ClientManager clients;
    private final EnergyService energy;

    @Inject
    BattleTauntInteraction(BattleTaunt skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                           ClientManager clients, EnergyService energy) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.energy = energy;
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (!clients.search().online(player).getGamer().isHoldingRightClick()
                || !energy.use(player, skill.getName(), skill.getEnergy(player, level) / 2, true)
                || !player.getInventory().getItemInMainHand().getType().name().contains("SWORD")
                || Footing.isInLiquid(player)) {
            return InteractionResult.Success.ADVANCE;
        }

        taunt(player, level);
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    /** One tick of the taunt: pulls the enemies along the brute's line of sight in. */
    void taunt(Player player, int level) {
        player.getWorld().playEffect(player.getLocation(), Effect.DESTROY_BLOCK, Material.DIAMOND_BLOCK.createBlockData());
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        for (int i = 0; i <= radius; i++) {
            pull(player, player.getEyeLocation().add(player.getLocation().getDirection().multiply(i)), radius);
        }
    }

    private void pull(Player player, Location location, double radius) {
        for (LivingEntity target : UtilEntity.getNearbyEnemies(player, location, radius)) {
            VelocityData velocityData = new VelocityData(UtilVelocity.getTrajectory(target, player), 0.3D, false, 0.0D, 0.0D, 1.0D, true);
            if (target instanceof Player) {
                if (UtilMath.offset(player.getLocation(), target.getLocation()) >= radius) {
                    UtilVelocity.velocity(target, player, velocityData);
                }
            } else {
                UtilVelocity.velocity(target, player, velocityData);
            }
        }
    }
}
