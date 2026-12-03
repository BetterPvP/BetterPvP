package me.mykindos.betterpvp.core.interaction.source;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The {@link ActorChainProvider}s core asks for an actor's own chains. Plugins register theirs on enable, through
 * {@code CoreServices}. Providers are asked in the order they were registered.
 */
@Singleton
public class ActorChainRegistry {

    private final List<ActorChainProvider> providers = new CopyOnWriteArrayList<>();

    @Inject
    public ActorChainRegistry() {
    }

    public void register(@NotNull ActorChainProvider provider) {
        if (!providers.contains(provider)) {
            providers.add(provider);
        }
    }

    public void unregister(@NotNull ActorChainProvider provider) {
        providers.remove(provider);
    }

    /**
     * @return whether any provider is registered, so callers can skip the lookup when none is
     */
    public boolean isEmpty() {
        return providers.isEmpty();
    }

    /**
     * Every registered provider's chains for this actor and item, in provider order.
     *
     * @param actor the actor
     * @param item  the item the input came from, or null
     * @return the chains, possibly empty
     */
    public @NotNull List<InteractionChain> getChains(@NotNull LivingEntity actor, @Nullable ItemStack item) {
        if (providers.isEmpty()) {
            return List.of();
        }
        if (providers.size() == 1) {
            return providers.getFirst().getChains(actor, item);
        }
        final List<InteractionChain> chains = new ArrayList<>();
        for (ActorChainProvider provider : providers) {
            chains.addAll(provider.getChains(actor, item));
        }
        return chains;
    }

    /**
     * Tell every provider an actor has left.
     *
     * @param actorId the actor's unique ID
     */
    public void forget(@NotNull UUID actorId) {
        for (ActorChainProvider provider : providers) {
            provider.forget(actorId);
        }
    }
}
