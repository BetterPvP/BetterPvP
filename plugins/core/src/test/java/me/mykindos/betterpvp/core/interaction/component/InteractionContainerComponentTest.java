package me.mykindos.betterpvp.core.interaction.component;

import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.DisplayedInteraction;
import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.followup.InteractionFollowUps;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.item.ItemInstance;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Building an item's interaction chain, and the lore that lists its visible abilities. */
class InteractionContainerComponentTest {

    private final Interaction slash = new Named("slash");
    private final Interaction lunge = new Named("lunge");
    private final Interaction finisher = new Named("finisher");
    private final Interaction cheer = new Named("cheer");
    private final Interaction sulk = new Named("sulk");
    private final Interaction tidy = new Named("tidy");

    @Test
    void chainsHangOffTheirRootAndUpStepsBackForASiblingBranch() {
        final InteractionContainerComponent container = InteractionContainerComponent.builder()
                .hiddenRoot(InteractionInputs.LEFT_CLICK, slash, Timing.millis(500))
                .chain(InteractionInputs.LEFT_CLICK, Timing.millis(400), lunge)
                .up()
                .chain(InteractionInputs.RIGHT_CLICK, Timing.millis(400), InputCount.of(2), finisher)
                .build();

        final InteractionChainNode root = container.findRoot(InteractionInputs.LEFT_CLICK).orElseThrow();
        assertSame(slash, root.getInteraction());
        assertFalse(root.hasDisplay(), "a hidden root stays out of the lore");
        assertEquals(500, root.getTimeoutMillis(null));
        assertSame(lunge, root.findChild(InteractionInputs.LEFT_CLICK).orElseThrow().getInteraction());
        final InteractionChainNode branch = root.findChild(InteractionInputs.RIGHT_CLICK).orElseThrow();
        assertSame(finisher, branch.getInteraction());
        assertEquals(2, branch.getRequiredInputCount(null));
        assertSame(root, branch.getParent());
        assertTrue(container.findRoot(InteractionInputs.SWAP_HAND).isEmpty());
    }

    @Test
    void followUpsAddUpOnTheNodeTheyFollow() {
        final InteractionContainerComponent container = InteractionContainerComponent.builder()
                .hiddenRoot(InteractionInputs.RIGHT_CLICK, slash)
                .onComplete(cheer)
                .onFail(sulk)
                .then(tidy)
                .onComplete(lunge)
                .build();

        final InteractionFollowUps followUps = container.findRoot(InteractionInputs.RIGHT_CLICK).orElseThrow()
                .getFollowUps();
        assertEquals(List.of(cheer, lunge), followUps.getOnComplete());
        assertEquals(List.of(sulk), followUps.getOnFail());
        assertEquals(List.of(tidy), followUps.getAlways());
        assertTrue(followUps.hasFollowUps());
    }

    @Test
    void followUpsCanBeBuiltOnTheirOwnButNotEmpty() {
        assertNull(InteractionFollowUps.builder().buildOrNull());
        assertThrows(IllegalStateException.class, () -> InteractionFollowUps.builder().build());

        final InteractionFollowUps built = InteractionFollowUps.builder()
                .onComplete(cheer, lunge).onFail(sulk, tidy).then(slash, finisher).buildOrNull();
        assertEquals(List.of(cheer, lunge), built.getOnComplete());
        assertEquals(List.of(sulk, tidy), built.getOnFail());
        assertEquals(List.of(slash, finisher), built.getAlways());
    }

    @Test
    @SuppressWarnings("removal")
    void theOldFollowUpSetterStillReplacesThem() {
        final InteractionFollowUps followUps = InteractionFollowUps.builder().onFail(sulk).build();
        final InteractionContainerComponent container = InteractionContainerComponent.builder()
                .hiddenRoot(InteractionInputs.RIGHT_CLICK, slash)
                .withFollowUps(followUps)
                .build();

        assertSame(followUps, container.findRoot(InteractionInputs.RIGHT_CLICK).orElseThrow().getFollowUps());
    }

    @Test
    void theBuilderRefusesStepsThatHaveNothingToHangFrom() {
        assertThrows(IllegalStateException.class, () -> InteractionContainerComponent.builder().build());
        assertThrows(IllegalStateException.class, () -> InteractionContainerComponent.builder()
                .chain(InteractionInputs.LEFT_CLICK, Timing.ZERO, slash));
        assertThrows(IllegalStateException.class, () -> InteractionContainerComponent.builder().onComplete(cheer));
        assertThrows(IllegalStateException.class, () -> InteractionContainerComponent.builder().up());
        assertThrows(IllegalStateException.class, () -> InteractionContainerComponent.builder()
                .hiddenRoot(InteractionInputs.LEFT_CLICK, slash).up());
        assertThrows(IllegalStateException.class, () -> InteractionContainerComponent.builder()
                .hiddenRoot(InteractionInputs.LEFT_CLICK, slash).toRoot().then(cheer));
    }

    @Test
    void theLoreListsEachVisibleAbilityByInputWithABlankLineBetween() {
        final InteractionContainerComponent container = InteractionContainerComponent.builder()
                .root(InteractionInputs.RIGHT_CLICK, "Blink", "Teleport ahead", slash)
                .root(InteractionInputs.LEFT_CLICK, Component.text("Smite", NamedTextColor.RED),
                        Component.text("Strike down"), lunge, Timing.seconds(1))
                .hiddenRoot(InteractionInputs.SWAP_HAND, finisher)
                .build();

        final List<Component> lines = container.getLines(null);

        assertEquals(5, lines.size());
        assertEquals("Smite", text(lines.get(0)), "left-click sorts before right-click");
        assertEquals(NamedTextColor.RED, lines.get(0).color(), "its own colour wins over the yellow default");
        assertEquals("Strike down", text(lines.get(1)));
        assertEquals(Component.empty(), lines.get(2));
        assertEquals("Blink", text(lines.get(3)));
        assertEquals(NamedTextColor.YELLOW, lines.get(3).color());
        assertEquals(NamedTextColor.WHITE, lines.get(4).color());
        assertEquals(2, container.getLorePage());
        assertEquals(-1, container.getRenderPriority());
    }

    @Test
    void aDisplayedInteractionNamesItselfInTheLore() {
        final InteractionContainerComponent container = InteractionContainerComponent.builder()
                .root(InteractionInputs.RIGHT_CLICK, new Shown())
                .root(InteractionInputs.LEFT_CLICK, new Shown(), Timing.ZERO, Timing.millis(100))
                .root(InteractionInputs.SHIFT_LEFT_CLICK, "Hop", "Up", slash, Timing.ZERO)
                .build();

        final List<Component> lines = container.getLines(null);
        assertEquals("Flare", text(lines.getFirst()));
        assertEquals(100, container.findRoot(InteractionInputs.LEFT_CLICK).orElseThrow().getMinimumDelayMillis(null));

        final InteractionContainerComponent copy = (InteractionContainerComponent) container.copy();
        assertNotSame(container, copy);
        assertSame(container.getChain(), copy.getChain(), "a copy shares the chain, which is never changed once built");
        assertEquals(InteractionContainerComponent.KEY, copy.getNamespacedKey());
    }

    private static String text(Component component) {
        return ((TextComponent) component).content();
    }

    private static class Named extends AbstractInteraction {

        private Named(String name) {
            super(name);
        }

        @Override
        protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                        @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            return InteractionResult.Success.ADVANCE;
        }
    }

    private static final class Shown extends Named implements DisplayedInteraction {

        private Shown() {
            super("flare");
        }

        @Override
        public @NotNull Component getDisplayName() {
            return Component.text("Flare");
        }

        @Override
        public @NotNull Component getDisplayDescription() {
            return Component.text("Lights the way");
        }
    }
}
