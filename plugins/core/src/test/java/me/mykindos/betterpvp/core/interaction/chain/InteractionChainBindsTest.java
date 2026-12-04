package me.mykindos.betterpvp.core.interaction.chain;

import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Which inputs a chain binds, which dispatch asks for every actor chain on every input, is cached but must follow the
 * chain as it gains roots and children.
 */
class InteractionChainBindsTest {

    @Test
    void bindsRootsAndInputsAnywhereBelowThem() {
        final InteractionChainNode root = node(InteractionInputs.RIGHT_CLICK);
        final InteractionChainNode child = node(InteractionInputs.LEFT_CLICK);
        root.addChild(child);
        child.addChild(node(InteractionInputs.JUMP));
        final InteractionChain chain = new InteractionChain();
        chain.addRoot(root);

        assertTrue(chain.binds(InteractionInputs.RIGHT_CLICK));
        assertTrue(chain.binds(InteractionInputs.LEFT_CLICK));
        assertTrue(chain.binds(InteractionInputs.JUMP));
        assertFalse(chain.binds(InteractionInputs.TICK));
    }

    @Test
    void sneakingClicksFallBackToPlainOnes() {
        final InteractionChain chain = new InteractionChain();
        chain.addRoot(node(InteractionInputs.RIGHT_CLICK));

        assertTrue(chain.binds(InteractionInputs.SHIFT_RIGHT_CLICK));
        assertFalse(chain.binds(InteractionInputs.SHIFT_LEFT_CLICK));
    }

    @Test
    void seesRootsAndChildrenAddedAfterItWasAsked() {
        final InteractionChainNode root = node(InteractionInputs.RIGHT_CLICK);
        final InteractionChain chain = new InteractionChain();
        chain.addRoot(root);
        assertFalse(chain.binds(InteractionInputs.LEFT_CLICK));
        assertFalse(chain.binds(InteractionInputs.TICK));

        root.addChild(node(InteractionInputs.LEFT_CLICK));
        chain.addRoot(node(InteractionInputs.TICK));

        assertTrue(chain.binds(InteractionInputs.LEFT_CLICK));
        assertTrue(chain.binds(InteractionInputs.TICK));
    }

    private static InteractionChainNode node(InteractionInput input) {
        return new InteractionChainNode(input, mock(Interaction.class), Timing.ZERO, Timing.ZERO, InputCount.ONE);
    }
}
