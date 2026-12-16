package me.mykindos.betterpvp.core.interaction.source;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Sends an input to every chain it can reach: the chain of the item it came from, then the actor's own chains from
 * {@link ActorChainRegistry}.
 * <p>
 * <b>Precedence.</b>
 * <ul>
 *     <li><b>Inputs that allow several roots</b> ({@link InteractionInput#allowsMultipleRoots()}: damage dealt and
 *     taken, kills, projectile hits, bow shots and the like) go to every chain: the item's first, then each actor chain. An
 *     armour-sourced passive therefore fires whatever is held.</li>
 *     <li><b>Other inputs</b> (clicks, drop, swap, throw...) go to one chain, the first that takes them:
 *     <ol>
 *         <li>an actor chain that is <i>busy</i> (running an interaction, or waiting for the next input of a combo)
 *         and binds the input. It keeps the input even when it does nothing with it, so a channel keeps the
 *         repeated clicks that sustain it, even when the item also binds that click;</li>
 *         <li>the held item's chain, so an item ability beats a skill on the same input when neither is running;</li>
 *         <li>the actor chains, in provider order.</li>
 *     </ol></li>
 * </ul>
 * An actor chain is only offered an input that one of its nodes binds. An actor chain that is running something
 * therefore never swallows unrelated inputs (a left click during a right-click channel still reaches the item and
 * still lands its hit). {@link InteractionInputs#TICK} is offered to the item's chain on the same terms, because a
 * chain that is mid-way through would otherwise take every tick as a consumed input. A tick that no chain binds
 * costs a base item lookup and never resolves the held item.
 * <p>
 * With no provider registered this is exactly the old item-only routing.
 */
@Singleton
public class InteractionDispatcher {

    private final ItemFactory itemFactory;
    private final InteractionExecutor executor;
    private final ActiveInteractionTracker tracker;
    private final ActorChainRegistry registry;

    @Inject
    public InteractionDispatcher(ItemFactory itemFactory, InteractionExecutor executor,
                                 ActiveInteractionTracker tracker, ActorChainRegistry registry) {
        this.itemFactory = itemFactory;
        this.executor = executor;
        this.tracker = tracker;
        this.registry = registry;
    }

    /**
     * Send an input to the item's chain and the actor's chains.
     *
     * @param entity             the actor
     * @param input              the input
     * @param item               the item the input came from (main hand, bow, dropped item), or null if none
     * @param executionDataSetup optional callback to set execution-scoped data
     * @return true if any chain ran or consumed the input
     */
    public boolean dispatch(@NotNull LivingEntity entity, @NotNull InteractionInput input, @Nullable ItemStack item,
                            @Nullable Consumer<InteractionContext> executionDataSetup) {
        final List<InteractionChain> actorChains = actorChains(entity, input, item);
        final InteractionChain itemChain;
        final ItemInstance instance;
        if (input == InteractionInputs.TICK) {
            // A tick goes to every player every tick, so the held item is only resolved once a chain binds it
            itemChain = boundItemChain(item, input);
            if (itemChain == null && actorChains.isEmpty()) {
                return false;
            }
            instance = resolve(item);
        } else {
            instance = resolve(item);
            itemChain = instance == null ? null : instance.getComponent(InteractionContainerComponent.class)
                    .map(InteractionContainerComponent::getChain)
                    .orElse(null);
        }

        if (actorChains.isEmpty()) {
            return itemChain != null && run(entity, input, itemChain, instance, item, executionDataSetup);
        }

        if (input.allowsMultipleRoots()) {
            boolean any = itemChain != null && run(entity, input, itemChain, instance, item, executionDataSetup);
            for (InteractionChain chain : actorChains) {
                any |= run(entity, input, chain, instance, item, executionDataSetup);
            }
            return any;
        }

        final UUID actorId = entity.getUniqueId();
        final List<InteractionChain> idle = new ArrayList<>(actorChains.size());
        for (InteractionChain chain : actorChains) {
            if (isBusy(actorId, chain)) {
                // The chain is mid-way through: it gets the input, and keeps it even if it doesn't act on it (a
                // repeated click during a channel), so the click never falls through to the item
                run(entity, input, chain, instance, item, executionDataSetup);
                return true;
            }
            idle.add(chain);
        }
        if (itemChain != null && run(entity, input, itemChain, instance, item, executionDataSetup)) {
            return true;
        }
        for (InteractionChain chain : idle) {
            if (run(entity, input, chain, instance, item, executionDataSetup)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Send an input that allows several roots to the actor's own chains only, never to the item's. For inputs fired
     * so often that resolving the held item each time would cost too much, such as {@link
     * me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs}.
     *
     * @param entity             the actor
     * @param input              the input, which must allow several roots
     * @param item               the item the input came from, which picks the actor's chains (a weapon slot)
     * @param executionDataSetup optional callback to set execution-scoped data
     * @return true if any chain ran or consumed the input
     */
    public boolean dispatchToActorChains(@NotNull LivingEntity entity, @NotNull InteractionInput input,
                                         @Nullable ItemStack item,
                                         @Nullable Consumer<InteractionContext> executionDataSetup) {
        if (!input.allowsMultipleRoots()) {
            throw new IllegalArgumentException(input.getName() + " goes to one chain; use dispatch");
        }
        boolean any = false;
        for (InteractionChain chain : actorChains(entity, input, item)) {
            any |= run(entity, input, chain, null, item, executionDataSetup);
        }
        return any;
    }

    /**
     * @return whether the item's chain or one of the actor's chains binds the input, so a caller firing an input
     * nobody asked for (a tick) can skip actors that have nothing bound to it
     */
    public boolean binds(@NotNull LivingEntity entity, @NotNull InteractionInput input, @Nullable ItemStack item) {
        return boundItemChain(item, input) != null || !actorChains(entity, input, item).isEmpty();
    }

    /**
     * @return whether a root of the chain, or a node anywhere below one, starts on this input
     */
    public static boolean binds(@NotNull InteractionChain chain, @NotNull InteractionInput input) {
        return chain.binds(input);
    }

    /**
     * @return whether the chain is running an interaction for the actor, or waiting for the next input of a combo
     */
    private boolean isBusy(@NotNull UUID actorId, @NotNull InteractionChain chain) {
        return tracker.isRunning(actorId, chain)
                || executor.getRouter().getStateManager().findActiveChain(actorId, chain).isPresent();
    }

    private @NotNull List<InteractionChain> actorChains(@NotNull LivingEntity entity, @NotNull InteractionInput input,
                                                        @Nullable ItemStack item) {
        if (registry.isEmpty()) {
            return List.of();
        }
        final List<InteractionChain> all = registry.getChains(entity, item);
        if (all.isEmpty()) {
            return List.of();
        }
        final List<InteractionChain> bound = new ArrayList<>(all.size());
        for (InteractionChain chain : all) {
            if (binds(chain, input)) {
                bound.add(chain);
            }
        }
        return bound;
    }

    /**
     * The item's chain if it binds the input, found from its base item without resolving the item. An item's chain
     * comes from its base item only (it is never stored on the stack), so this is the chain a resolved item would have.
     */
    private @Nullable InteractionChain boundItemChain(@Nullable ItemStack item, @NotNull InteractionInput input) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        return itemFactory.getBaseItem(item)
                .flatMap(baseItem -> baseItem.getComponent(InteractionContainerComponent.class))
                .map(InteractionContainerComponent::getChain)
                .filter(chain -> binds(chain, input))
                .orElse(null);
    }

    private @Nullable ItemInstance resolve(@Nullable ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        return itemFactory.fromItemStack(item).orElse(null);
    }

    private boolean run(@NotNull LivingEntity entity, @NotNull InteractionInput input, @NotNull InteractionChain chain,
                        @Nullable ItemInstance instance, @Nullable ItemStack item,
                        @Nullable Consumer<InteractionContext> executionDataSetup) {
        return executor.processInput(entity, input, chain, instance, item, tracker.getActiveInteractions(),
                executionDataSetup);
    }
}
