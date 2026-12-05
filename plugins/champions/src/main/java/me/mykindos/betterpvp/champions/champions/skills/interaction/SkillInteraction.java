package me.mykindos.betterpvp.champions.champions.skills.interaction;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.condition.ConditionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * A skill's behaviour on core's interaction system (ADR 0001). The skill class keeps its config, level scaling,
 * description and tags; a subclass of this holds what the skill does. Each subclass has an {@code @Inject} constructor,
 * states its skill and trigger, and is bound in its role's module with {@code @Binds @IntoSet SkillInteraction<?>}.
 * A skill runs here exactly when one is bound for it; {@link SkillChainProvider} puts it in the chain of the skill's
 * slot for every player whose build holds the skill.
 * <p>
 * <b>Starting.</b> The player's effective level is fixed when an execution starts (a start condition refuses players
 * without the skill). An <i>active</i> skill then fires a {@link SkillInteractionUseEvent}, and runs its steps from
 * inside it where {@code SkillListener} runs a listener skill's: {@link #beforeCosts} and the costs at {@code HIGH},
 * {@link #start} at {@code HIGHEST}. Every gate, message and stat therefore behaves as it did. A passive, and any
 * {@link #getBackground() background} interaction, never fires the use event (it never did; firing it on every hit
 * would run the silence and safe-zone gates and their messages) and goes straight to {@link #start}.
 * <p>
 * <b>Champions cooldowns, not {@code CooldownInteraction}.</b> Costs are {@link SkillCosts}: energy then cooldown,
 * read through the stat lookup and its floors, with the cancellable, action-bar and priority options. A skill whose
 * cooldown waits for it to end ({@link CooldownSkill#isDelayedSkill()}) starts it when the execution finishes. A
 * {@link #beforeCosts} result is a use that costs nothing and starts no cooldown, such as Leap's wall kick.
 * <p>
 * <b>Gate behaviour is explicit.</b> There is no {@code canUse} any more. A ported skill moves whatever its
 * {@code canUse} or {@code shouldCancel*} did into {@link #beforeCosts}, a start condition or a sustain condition.
 * <p>
 * <b>Channels.</b> {@link #start} may return {@link InteractionResult.Running}; later runs go to {@link #tick}.
 * {@link ChannelInterrupts} gives the sustain conditions a {@code ChannelSkill} had as listeners. A channel or charge
 * keeps its {@link ChargeData} under {@link #CHARGE}, and says whether to show a shield with {@link #blockingItem},
 * which is where {@link RunningSkills} reads them for the action bar and the shield.
 * <p>
 * Instances are singletons and hold no per-player state: that lives in the context, or the actor scope
 * ({@code ActorStateStore}) for state that outlives an execution.
 *
 * @param <S> the skill
 */
@Getter
public abstract class SkillInteraction<S extends Skill> extends AbstractInteraction implements SkillInteractionBinding {

    /** The level the skill runs at, fixed when the execution starts. */
    public static final ChainKey<Integer> LEVEL = ChainKey.ofInt("skill.level");

    /** The charge of a channelled or charged skill, read by the charge action bar. */
    public static final ChainKey<ChargeData> CHARGE = ChainKey.of("skill.charge");

    /** The click inputs whose sneaking variant starts a skill too. */
    private static final Map<InteractionInput, InteractionInput> SNEAKING = Map.of(
            InteractionInputs.RIGHT_CLICK, InteractionInputs.SHIFT_RIGHT_CLICK,
            InteractionInputs.LEFT_CLICK, InteractionInputs.SHIFT_LEFT_CLICK);

    /** Set once {@link #start} has run in this execution. */
    private static final ChainKey<Boolean> STARTED = ChainKey.of("skill.started");

    /** Set when this execution paid a cooldown that starts when it ends. */
    private static final ChainKey<Boolean> COOLDOWN_LATER = ChainKey.of("skill.cooldown_later");

    protected final S skill;
    private final InteractionInput trigger;
    protected final SkillLevelService levels;
    protected final SkillCosts costs;

    protected SkillInteraction(@NotNull S skill, @NotNull InteractionInput trigger, @NotNull SkillLevelService levels,
                               @NotNull SkillCosts costs) {
        super(skill.getName());
        this.skill = skill;
        this.trigger = trigger;
        this.levels = levels;
        this.costs = costs;
        if (SNEAKING.containsKey(trigger)) {
            // What SkillActivationListener skipped: a click on a block the player uses instead (a door, chest, log,
            // stair or fence), or the click right after opening a door
            addStartCondition((actor, context) -> BlockKinds.usable(context.getOrNull(InputMeta.CLICKED_BLOCK))
                    || (actor.getEntity() instanceof Player player && costs.hasCooldown(player, "DoorAccess"))
                    ? ConditionResult.fail() : ConditionResult.success());
        }
        addStartCondition((actor, context) -> {
            if (!(actor.getEntity() instanceof Player player)) {
                return ConditionResult.fail();
            }
            final int level = levels.getEffectiveLevel(player, skill);
            if (level <= 0) {
                return ConditionResult.fail();
            }
            context.set(LEVEL, level);
            return ConditionResult.success();
        });
    }

    @Override
    public @NotNull InteractionInput getTrigger() {
        return trigger;
    }

    /**
     * A skill click starts the skill whether or not the player sneaks, as it always did, so a click trigger also gets
     * a root for its sneaking input.
     */
    @Override
    public @NotNull List<InteractionChainNode> createNodes() {
        final InteractionInput sneaking = SNEAKING.get(trigger);
        if (sneaking == null) {
            return List.of(createNode());
        }
        return List.of(createNode(), new InteractionChainNode(sneaking, this, Timing.ZERO, Timing.ZERO, InputCount.ONE));
    }

    @Override
    public @NotNull SkillInteraction<S> getInteraction() {
        return this;
    }

    /**
     * Interactions that run whatever the player holds, beside this one: ticks, damage and the like. They must start
     * on inputs that allow several roots. For a weapon skill they live in a chain of their own that is always offered;
     * a passive's chain is always offered anyway.
     */
    public @NotNull List<SkillInteraction<S>> getBackground() {
        return List.of();
    }

    @Override
    public @NotNull List<InteractionChainNode> createBackgroundNodes() {
        return getBackground().stream().map(SkillInteractionBinding::createNode).toList();
    }

    /**
     * @return whether starting this fires the use event: an active skill's own interaction does; a passive, a global
     * skill and a background interaction never do
     */
    protected boolean firesUseEvent() {
        return !skill.getType().isPassive() && skill.getType() != SkillType.GLOBAL;
    }

    @Override
    protected final @NotNull InteractionResult doExecute(@NotNull InteractionActor actor,
                                                         @NotNull InteractionContext context,
                                                         @Nullable ItemInstance itemInstance,
                                                         @Nullable ItemStack itemStack) {
        final Player player = (Player) actor.getEntity();
        final int level = context.getOrDefault(LEVEL, 1);
        if (!context.has(InputMeta.FIRST_RUN)) {
            return tick(player, level, context);
        }
        if (!firesUseEvent()) {
            return started(player, level, context);
        }

        final InteractionResult[] result = new InteractionResult[1];
        UtilServer.callEvent(new SkillInteractionUseEvent(player, skill, level, new SkillInteractionUseEvent.Use() {
            @Override
            public boolean payCosts() {
                final InteractionResult handled = beforeCosts(player, level, context);
                if (handled != null) {
                    result[0] = handled;
                    return false;
                }
                return switch (SkillInteraction.this.payCosts(player, level, context)) {
                    case PAID -> true;
                    case PAID_COOLDOWN_LATER -> {
                        context.set(COOLDOWN_LATER, true);
                        yield true;
                    }
                    case REFUSED -> {
                        result[0] = new InteractionResult.Fail(InteractionResult.FailReason.COOLDOWN);
                        yield false;
                    }
                };
            }

            @Override
            public boolean activate() {
                result[0] = started(player, level, context);
                return result[0].isSuccess() || result[0] instanceof InteractionResult.Running;
            }
        }));
        // Null when a gate before the costs refused it: disabled, impaired, a safe zone, a game rule...
        return result[0] != null ? result[0] : new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
    }

    private @NotNull InteractionResult started(@NotNull Player player, int level, @NotNull InteractionContext context) {
        context.set(STARTED, true);
        return start(player, level, context);
    }

    /**
     * Runs where a listener skill's {@code canUse} ran: after every gate, before the costs. Return a result to end
     * the use here without paying for it (the use event is cancelled, so it counts as no use), or null to go on.
     */
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        return null;
    }

    /**
     * Pays for a use once {@link #beforeCosts} lets it go on: the skill's energy and cooldown through
     * {@link SkillCosts}. An override that changes what a use costs, such as charges ({@code ChargesInteraction}),
     * pays its own way here.
     */
    protected @NotNull SkillCosts.Outcome payCosts(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
        return costs.pay(player, skill, level);
    }

    /**
     * Runs once per use, after every gate has passed and the costs are paid: what a listener skill's
     * {@code activate} did, or a passive's handler. Return {@link InteractionResult.Running} to keep running.
     */
    protected abstract @NotNull InteractionResult start(@NotNull Player player, int level,
                                                        @NotNull InteractionContext context);

    /**
     * Runs on each later tick of an execution that returned {@link InteractionResult.Running}, while its sustain
     * conditions hold.
     */
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * @return what the player blocks with while this runs (a shield, or {@code RightClickEvent}'s invisible one), or
     * null for none
     */
    public @Nullable ItemStack blockingItem(@NotNull Player player, @NotNull InteractionContext context) {
        return null;
    }

    /**
     * @return what the player blocks with on a right click with the skill's weapon while the skill is <i>not</i>
     * running (Shield Smash and Unstoppable Force show a shield whenever they are ready), or null for none
     */
    public @Nullable ItemStack idleBlockingItem(@NotNull Player player) {
        return null;
    }

    /**
     * Runs once an execution that {@link #start started} has ended, however it ended (finished, interrupted,
     * cancelled, timed out).
     */
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
    }

    @Override
    public final void then(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                           @NotNull InteractionResult result, @Nullable ItemInstance itemInstance,
                           @Nullable ItemStack itemStack) {
        if (!(actor.getEntity() instanceof Player player) || !context.has(LEVEL)) {
            return; // refused before it started
        }
        final int level = context.getOrDefault(LEVEL, 1);
        if (context.remove(COOLDOWN_LATER).isPresent() && skill instanceof CooldownSkill cooldownSkill
                && player.isOnline() && !player.isDead()) {
            costs.startCooldown(player, cooldownSkill, level);
        }
        if (context.remove(STARTED).isPresent()) {
            end(player, level, context, result);
        }
    }
}
