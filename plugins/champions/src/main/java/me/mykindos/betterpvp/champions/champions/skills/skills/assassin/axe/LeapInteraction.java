package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.scheduler.BPVPTask;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Leap, on right click with an axe: leap forward, or kick off a wall.
 * <p>
 * The listener skill hid its wall kick in {@code canUse}, so it ran after every gate but before the cooldown, and
 * fired even while Leap was on cooldown. Here it is {@link #beforeCosts}, the same step: a wall kick costs its own
 * energy, starts only its short internal cooldown, and counts as no use of Leap.
 */
@Singleton
public class LeapInteraction extends SkillInteraction<Leap> {

    private final TaskScheduler taskScheduler;
    private final EffectManager effects;
    private final EnergyService energy;
    private final CooldownManager cooldowns;

    @Inject
    LeapInteraction(Leap skill, SkillLevelService levels, SkillCosts costs, TaskScheduler taskScheduler,
                    EffectManager effects, EnergyService energy, CooldownManager cooldowns) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.taskScheduler = taskScheduler;
        this.effects = effects;
        this.energy = energy;
        this.cooldowns = cooldowns;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        return wallKick(player) ? InteractionResult.Success.ADVANCE : null;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        doLeap(player, false);
        return InteractionResult.Success.ADVANCE;
    }

    void doLeap(Player player, boolean wallkick) {
        doLeap(player, wallkick, 1.0);
    }

    /**
     * @param strength how much stronger than Leap's own the leap is (Springheel); a wall kick ignores it
     */
    void doLeap(Player player, boolean wallkick, double strength) {
        if (!wallkick) {
            VelocityData velocityData = new VelocityData(player.getLocation().getDirection(), skill.getLeapStrength() * strength, false, 0.0D, 0.2D, 1.0D, true);
            UtilVelocity.velocity(player, null, velocityData, VelocityType.CUSTOM);
        } else {
            Vector vec = player.getLocation().getDirection();
            vec.setY(0);
            VelocityData velocityData = new VelocityData(vec, skill.getWallKickStrength(), false, 0.0D, 0.8D, 2.0D, true);
            UtilVelocity.velocity(player, null, velocityData, VelocityType.CUSTOM);
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.assassin.leap.wall-kick", Translations.component("champions.skill.assassin.leap.wall-kick-name").color(NamedTextColor.GREEN));
        }

        player.getWorld().spawnEntity(player.getLocation(), EntityType.LLAMA_SPIT);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BAT_TAKEOFF, 2.0F, 1.2F);

        taskScheduler.addTask(new BPVPTask(player.getUniqueId(), uuid -> !Footing.isGrounded(uuid), uuid -> {
            Player target = Bukkit.getPlayer(uuid);
            if (target != null) {
                effects.addEffect(player, player, EffectTypes.NO_FALL, skill.getName(), (int) skill.getFallDamageLimit(),
                        250L, true, true, Footing::isGrounded);
            }
        }, 1000));
    }

    boolean wallKick(Player player) {
        if (energy.getEnergy(player.getUniqueId()) < skill.getWallkickEnergyCost()) {
            return false;
        }

        if (cooldowns.use(player, "Wall Kick", skill.getWallKickInternalCooldown(), false)) {
            Vector vec = player.getLocation().getDirection();
            boolean[] directionFlags = getDirectionFlags(vec);

            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if ((x != 0) || (z != 0)) {
                        if (isWallKickable(directionFlags, x, z, player)) {
                            Block forward = getForwardBlock(vec, player);
                            if (BlockKinds.airFoliage(forward)) {
                                if (energy.use(player, skill.getName(), skill.getWallkickEnergyCost(), true)) {
                                    doLeap(player, true);
                                    return true;
                                }
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    private boolean[] getDirectionFlags(Vector vec) {
        boolean xPos = vec.getX() >= 0.0D;
        boolean zPos = vec.getZ() >= 0.0D;
        return new boolean[]{xPos, zPos};
    }

    private boolean isWallKickable(boolean[] directionFlags, int x, int z, Player player) {
        boolean xPos = directionFlags[0];
        boolean zPos = directionFlags[1];
        if (((!xPos) || (x <= 0)) && ((!zPos) || (z <= 0)) && ((xPos) || (x >= 0)) && ((zPos) || (z >= 0))) {
            Block back = player.getLocation().getBlock().getRelative(x, 0, z);
            if (!BlockKinds.airFoliage(back)) {
                return back.getLocation().getY() == Math.floor(player.getLocation().getY());
            }
        }
        return false;
    }

    private Block getForwardBlock(Vector vec, Player player) {
        Block forward;
        if (Math.abs(vec.getX()) > Math.abs(vec.getZ())) {
            if (vec.getX() >= 0) {
                forward = player.getLocation().getBlock().getRelative(1, 1, 0);
            } else {
                forward = player.getLocation().getBlock().getRelative(-1, 1, 0);
            }
        } else if (vec.getZ() >= 0) {
            forward = player.getLocation().getBlock().getRelative(0, 1, 1);
        } else {
            forward = player.getLocation().getBlock().getRelative(0, 1, -1);
        }
        return forward;
    }
}
