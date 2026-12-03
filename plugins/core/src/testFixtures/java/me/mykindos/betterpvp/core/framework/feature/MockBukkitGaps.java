package me.mykindos.betterpvp.core.framework.feature;

import com.google.common.collect.ImmutableMultimap;
import net.bytebuddy.agent.ByteBuddyAgent;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.bytecode.assign.Assigner;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Registry;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.mockbukkit.mockbukkit.block.BlockMock;
import org.mockbukkit.mockbukkit.entity.EntityMock;
import org.mockbukkit.mockbukkit.entity.LivingEntityMock;
import org.mockbukkit.mockbukkit.inventory.ItemFactoryMock;
import org.mockbukkit.mockbukkit.inventory.ItemTypeMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static net.bytebuddy.matcher.ElementMatchers.is;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;

/**
 * Fills in MockBukkit methods that throw {@code UnimplementedOperationException}, which JUnit reports as a skipped
 * test rather than a failure, so a test that reaches one is silently skipped.
 */
public final class MockBukkitGaps {

    private static boolean filled;
    private static boolean passableFilled;
    private static boolean entitiesFilled;
    private static boolean hoversFilled;

    private MockBukkitGaps() {
    }

    /**
     * Loads MockBukkit's item registry on the calling thread. MockBukkit fills a registry the first time it is read,
     * into a plain map with no locking, and the item registry's vanilla loader reads it from a parallel stream. Left to
     * that, several threads fill it at once and some materials can go missing, so they read as not an item. Call this
     * after starting MockBukkit and before building an {@code ItemRegistry}.
     */
    public static void loadItemRegistry() {
        Registry.ITEM.forEach(type -> {
        });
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

    /**
     * Makes no entity stand in a bubble column, makes wearing down an item a living entity holds leave the item as it
     * was, and makes a world ray trace hit nothing. Movement abilities read the first, item abilities do the second, and
     * dashes and projectiles trace for what they pass through, so without this using them is skipped.
     */
    public static synchronized void fillEntityGaps() {
        if (entitiesFilled) {
            return;
        }
        new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .type(is(EntityMock.class))
                .transform((builder, type, loader, module, domain) ->
                        builder.visit(Advice.to(NotInBubbleColumn.class).on(named("isInBubbleColumn"))))
                .type(is(LivingEntityMock.class))
                .transform((builder, type, loader, module, domain) ->
                        builder.visit(Advice.to(ItemUnworn.class)
                                .on(named("damageItemStack").and(takesArgument(0, ItemStack.class)))))
                .type(is(WorldMock.class))
                .transform((builder, type, loader, module, domain) ->
                        builder.visit(Advice.to(HitsNothing.class)
                                .on(named("rayTrace").or(named("rayTraceEntities")).or(named("rayTraceBlocks")))))
                .installOn(ByteBuddyAgent.install());
        entitiesFilled = true;
    }

    /** Skips the method's body, which only throws, and answers that the entity is not in a bubble column. */
    static final class NotInBubbleColumn {

        private NotInBubbleColumn() {
        }

        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        static boolean skip() {
            return true;
        }

        @Advice.OnMethodExit
        static void answer(@Advice.Return(readOnly = false) boolean inColumn) {
            inColumn = false;
        }
    }

    /** Skips the method's body, which only throws, so the trace answers null: nothing was hit. */
    static final class HitsNothing {

        private HitsNothing() {
        }

        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        static boolean skip() {
            return true;
        }
    }

    /** Skips the method's body, which only throws, and answers with the item unchanged. */
    static final class ItemUnworn {

        private ItemUnworn() {
        }

        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        static boolean skip() {
            return true;
        }

        @Advice.OnMethodExit
        static void answer(@Advice.Argument(0) ItemStack item,
                           @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object result) {
            result = item;
        }
    }

    /**
     * Makes an item's hover show its type and amount. Broadcasts that name an item hover it, so without this sending one
     * is skipped.
     */
    public static synchronized void fillItemHovers() {
        if (hoversFilled) {
            return;
        }
        new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .type(is(ItemFactoryMock.class))
                .transform((builder, type, loader, module, domain) ->
                        builder.visit(Advice.to(ShowsTheItem.class).on(named("asHoverEvent"))))
                .installOn(ByteBuddyAgent.install());
        hoversFilled = true;
    }

    /** Skips the method's body, which only throws, and answers with a hover showing the item's type and amount. */
    static final class ShowsTheItem {

        private ShowsTheItem() {
        }

        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        static boolean skip() {
            return true;
        }

        @Advice.OnMethodExit
        static void answer(@Advice.Argument(0) ItemStack item,
                           @Advice.Return(readOnly = false, typing = Assigner.Typing.DYNAMIC) Object hover) {
            hover = HoverEvent.showItem(item.getType().key(), item.getAmount());
        }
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
