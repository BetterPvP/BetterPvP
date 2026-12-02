package me.mykindos.betterpvp.core.framework.feature;

import com.google.common.collect.ImmutableMultimap;
import net.bytebuddy.agent.ByteBuddyAgent;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.bytecode.assign.Assigner;
import org.bukkit.block.Block;
import org.mockbukkit.mockbukkit.block.BlockMock;
import org.mockbukkit.mockbukkit.inventory.ItemTypeMock;

import static net.bytebuddy.matcher.ElementMatchers.is;
import static net.bytebuddy.matcher.ElementMatchers.named;

/**
 * Fills in MockBukkit methods that throw {@code UnimplementedOperationException}, which JUnit reports as a skipped
 * test rather than a failure, so a test that reaches one is silently skipped.
 */
public final class MockBukkitGaps {

    private static boolean filled;
    private static boolean passableFilled;

    private MockBukkitGaps() {
    }

    /**
     * Makes every material report no default attribute modifiers. Building an item view reads them, so without this
     * any object that builds one in its constructor, as several Champions skills do, cannot be created in a test.
     */
    public static synchronized void fillDefaultAttributeModifiers() {
        if (filled) {
            return;
        }
        // The class is already loaded, so it is retransformed with its shape frozen and only the method body rewritten
        new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .type(is(ItemTypeMock.class))
                .transform((builder, type, loader, module, domain) ->
                        builder.visit(Advice.to(NoModifiers.class).on(named("getDefaultAttributeModifiers"))))
                .installOn(ByteBuddyAgent.install());
        filled = true;
    }

    /**
     * Makes a block passable when its material isn't solid. Placing a clan core reads it to find a safe spot, so
     * without this any test that claims land is skipped.
     */
    public static synchronized void fillBlockPassable() {
        if (passableFilled) {
            return;
        }
        new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .type(is(BlockMock.class))
                .transform((builder, type, loader, module, domain) ->
                        builder.visit(Advice.to(PassableWhenNotSolid.class).on(named("isPassable"))))
                .installOn(ByteBuddyAgent.install());
        passableFilled = true;
    }

    /** Skips the method's body, which only throws, and answers from the block's material. */
    static final class PassableWhenNotSolid {

        private PassableWhenNotSolid() {
        }

        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        static boolean skip() {
            return true;
        }

        @Advice.OnMethodExit
        static void answer(@Advice.This Block block, @Advice.Return(readOnly = false) boolean passable) {
            passable = !block.getType().isSolid();
        }
    }

    /** Skips the method's body, which only throws, and answers with no modifiers. */
    static final class NoModifiers {

        private NoModifiers() {
        }

        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        static boolean skip() {
            return true;
        }

        @Advice.OnMethodExit
        static void none(@Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object modifiers) {
            modifiers = ImmutableMultimap.of();
        }
    }
}
