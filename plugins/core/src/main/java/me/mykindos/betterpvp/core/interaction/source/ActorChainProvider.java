package me.mykindos.betterpvp.core.interaction.source;

import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Supplies interaction chains that belong to an actor rather than to the item they hold, such as the chains built
 * from a Champions player's skills. Register one with {@link ActorChainRegistry}.
 * <p>
 * The held item's own chain always gets an input first (see {@link InteractionDispatcher} for the full precedence),
 * so a provider only adds chains; it never hides an item's.
 * <p>
 * <b>Chains must be stable instances.</b> Running state is keyed by chain id, so a provider that built a new chain on
 * every call would drop a running channel on the next input. Return the same instance until what the chain is built
 * from changes; {@link ActorChainCache} does that and cleans up a replaced chain's running state.
 */
public interface ActorChainProvider {

    /**
     * The actor's chains for an input that came from {@code item}: usually the chain for that item's slot, plus any
     * chains that apply whatever is held (passives). Called on every input, so it should be a lookup, not a build.
     *
     * @param actor the actor the input belongs to
     * @param item  the item the input came from (the main hand, the bow, the dropped item), or null if there is none
     * @return the chains to offer the input to, in order; empty if the actor has none
     */
    @NotNull List<InteractionChain> getChains(@NotNull LivingEntity actor, @Nullable ItemStack item);

    /**
     * Forget everything held for an actor that has left. Their running interactions and chain state are already
     * removed by core.
     *
     * @param actorId the actor's unique ID
     */
    default void forget(@NotNull UUID actorId) {
    }
}
