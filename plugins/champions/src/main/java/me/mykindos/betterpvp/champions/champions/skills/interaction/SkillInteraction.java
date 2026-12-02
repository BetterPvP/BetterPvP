package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.ExecutionKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Spike (CLANS-225): the adapter between a Champions skill and the interaction system.
 * <p>
 * It does not extend {@code CooldownInteraction}, which can't express what skills need: a success that starts no
 * cooldown (Leap's wall kick), a cooldown that starts when a channel ends, a level-dependent energy cost (its
 * {@code getEnergyCost()} takes no actor), and the Champions cooldown options (cancellable, action bar predicate,
 * priority). The skill class stays the home of config, numbers and description. This class only runs it.
 */
public abstract class SkillInteraction<S extends Skill> extends AbstractInteraction {

    /** The level the skill was used at, fixed when it activates (see docs/SKILL_AUGMENTS.md). */
    public static final ExecutionKey<Integer> LEVEL = ExecutionKey.of("skill_level");

    protected final S skill;
    protected final SkillChainService chains;
    protected final CooldownManager cooldowns;

    protected SkillInteraction(@NotNull S skill, @NotNull SkillChainService chains, @NotNull CooldownManager cooldowns) {
        super(skill.getName());
        this.skill = skill;
        this.chains = chains;
        this.cooldowns = cooldowns;
    }

    @Override
    protected final @NotNull InteractionResult doExecute(@NotNull InteractionActor actor,
                                                         @NotNull InteractionContext context,
                                                         @Nullable ItemInstance itemInstance,
                                                         @Nullable ItemStack itemStack) {
        if (!(actor.getEntity() instanceof Player player)) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }

        // Interaction conditions run on every tick of a Running interaction. Skill gates must only run when it
        // starts, so they live here behind FIRST_RUN instead of in getConditions().
        if (context.has(InputMeta.FIRST_RUN)) {
            final int level = chains.level(player, skill);
            if (level <= 0) {
                return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
            }
            // Passives never fired PlayerUseSkillEvent; doing so would run the silence and safe-zone gates (and their
            // messages) on every hit
            if (!skill.getType().isPassive()) {
                final SkillInteractionUseEvent event = UtilServer.callEvent(new SkillInteractionUseEvent(player, skill, level));
                if (event.isCancelled()) {
                    return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
                }
            }
            context.set(LEVEL, level);
            return start(player, level, context);
        }

        return tick(player, context.getOrDefault(LEVEL, 1), context);
    }

    /** Runs the first time the skill fires, after every gate has passed. */
    protected abstract @NotNull InteractionResult start(@NotNull Player player, int level,
                                                        @NotNull InteractionContext context);

    /** Runs on each later tick of a skill that returned {@link InteractionResult.Running}. */
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return InteractionResult.Success.ADVANCE;
    }

    protected boolean onCooldown(@NotNull Player player) {
        if (!cooldowns.hasCooldown(player, skill.getName())) {
            return false;
        }
        if (skill instanceof CooldownSkill cooldownSkill && cooldownSkill.showCooldownFinished()) {
            cooldowns.informCooldown(player, skill.getName());
        }
        return true;
    }

    protected void startCooldown(@NotNull Player player, int level) {
        if (!(skill instanceof CooldownSkill cooldownSkill)) {
            return;
        }
        cooldowns.use(player, skill.getName(), cooldownSkill.getCooldown(level), cooldownSkill.showCooldownFinished(),
                true, cooldownSkill.isCancellable(), cooldownSkill::shouldDisplayActionBar, cooldownSkill.getPriority());
    }

    protected void sendUsed(@NotNull Player player, int level) {
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.used",
                skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
    }
}
