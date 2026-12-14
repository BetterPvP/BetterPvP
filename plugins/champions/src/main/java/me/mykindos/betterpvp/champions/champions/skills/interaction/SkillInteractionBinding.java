package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * A skill's behaviour as an interaction: the skill, the input that starts it, and the interaction that runs. A skill
 * runs on the interaction system exactly when one of these is bound for it, with {@code @Binds @IntoSet} in its role's
 * module (CLANS-227 onwards). {@link SkillChainProvider} puts it in the chain of the skill's slot for every player
 * whose build holds the skill.
 * <p>
 * The trigger lives here because it can't be worked out from the slot: weapon skills start on right click, drop or
 * left click, and passives on damage, the bow or ticks.
 * <p>
 * Instances must be stable: {@link SkillChainProvider} keeps a player's chain while the binding in its slot is the
 * same object, and rebuilds it (cancelling anything running) when it changes.
 */
public interface SkillInteractionBinding {

    /**
     * @return the skill this is the behaviour of
     */
    @NotNull Skill getSkill();

    /**
     * @return the input that starts it
     */
    @NotNull InteractionInput getTrigger();

    /**
     * @return the interaction that runs
     */
    @NotNull Interaction getInteraction();

    /**
     * Builds the root node of the slot's chain. A new node each call: each player gets their own chain.
     *
     * @return a root node that starts {@link #getInteraction()} on {@link #getTrigger()}
     */
    default @NotNull InteractionChainNode createNode() {
        return new InteractionChainNode(getTrigger(), getInteraction(), Timing.ZERO, Timing.ZERO, InputCount.ONE);
    }

    /**
     * Builds the roots of the slot's chain that start {@link #getInteraction()}: by default the one from
     * {@link #createNode()}. A new node each call.
     *
     * @return the roots
     */
    default @NotNull List<InteractionChainNode> createNodes() {
        return List.of(createNode());
    }

    /**
     * Builds roots that run whatever the player holds: ticks, damage and other inputs that allow several roots. A
     * weapon skill's go in a chain of their own that is always offered, so they run while another weapon is held; a
     * passive's go in its slot's chain. A new node each call.
     *
     * @return the background roots, none by default
     */
    default @NotNull List<InteractionChainNode> createBackgroundNodes() {
        return List.of();
    }
}
