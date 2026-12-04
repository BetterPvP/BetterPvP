package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargedSkill;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.jetbrains.annotations.NotNull;

/**
 * A ranger passive that charges while the bow is drawn (Heavy Arrows, Barrage): drawing the bow starts it, and after a
 * second of drawing the charge grows each tick until the bow is let go, when the shot reads it.
 * <p>
 * {@code BowChargeSkill} started the second's wait on a right click with a ranged weapon and charged in a map from an
 * updater. Here the draw is a running execution on the bow draw input, which only a bow sends; its {@link ChargeData}
 * is under {@link #CHARGE}, where the action bar and the shot read it. It ends once the bow is no longer drawn (a
 * crossbow keeps it while loaded), and {@link ChannelInterrupts} end it as {@code ChannelSkill}'s listeners did.
 */
abstract class BowChargeInteraction<S extends Skill & ChargedSkill> extends SkillInteraction<S> {

    private static final long UNTIL_STOPPED = Long.MAX_VALUE;
    /** How long the bow is drawn before it starts to charge, in milliseconds. */
    static final long WIND_UP = 1000;

    private static final ChainKey<Long> DRAWN_AT = ChainKey.ofLong("bow-charge:drawn-at");

    protected final RunningSkills running;

    BowChargeInteraction(S skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                         RunningSkills running) {
        super(skill, InteractionInputs.BOW_DRAW, levels, costs);
        this.running = running;
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        context.set(DRAWN_AT, System.currentTimeMillis());
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (undrawn(player) || cancels(player)) {
            return InteractionResult.Success.ADVANCE;
        }
        final ChargeData charge = context.getOrNull(CHARGE);
        if (charge == null) {
            final Long drawnAt = context.getOrNull(DRAWN_AT);
            if (drawnAt == null || System.currentTimeMillis() - drawnAt >= WIND_UP) {
                context.set(CHARGE, new ChargeData((float) skill.stat(player, SkillStat.CHARGE_RATE, chargePerSecond(level))));
            }
            return new InteractionResult.Running(UNTIL_STOPPED);
        }
        if (ticks(player, level, charge)) {
            charge.tick();
            charge.tickSound(player);
        }
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    /**
     * @return how much of a full charge the skill gains per second at {@code level}, before the stat lookup
     */
    protected abstract double chargePerSecond(int level);

    /**
     * @return whether the charge grows this tick; it holds where it is otherwise
     */
    protected boolean ticks(@NotNull Player player, int level, @NotNull ChargeData charge) {
        return true;
    }

    /**
     * @return whether the charge is lost, on top of the bow being let go or an interrupt
     */
    protected boolean cancels(@NotNull Player player) {
        return false;
    }

    /** Whether the ranged weapon in hand is no longer drawn: a bow let go, or a crossbow neither loading nor loaded. */
    static boolean undrawn(@NotNull Player player) {
        final ItemStack hand = player.getInventory().getItemInMainHand();
        if (!UtilItem.isRanged(hand)) {
            return true;
        }
        if (player.getActiveItem().getType() != Material.AIR) {
            return false;
        }
        if (hand.getType() == Material.CROSSBOW && hand.getItemMeta() instanceof CrossbowMeta meta) {
            return !meta.hasChargedProjectiles();
        }
        return hand.getType() == Material.BOW;
    }
}
