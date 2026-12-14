package me.mykindos.betterpvp.core.recipe.resolver;

import com.google.common.base.Preconditions;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.recipe.Recipe;
import me.mykindos.betterpvp.core.recipe.RecipeRegistry;
import org.jetbrains.annotations.Contract;

import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Looks up recipes based on a given set of parameters.
 * <p>
 * Two entry points are exposed:
 * <ul>
 *   <li>{@link #lookup(LookupParameter...)} — memoized. Identical queries (by {@code equals}/
 *       {@code hashCode} of their {@link LookupParameter}s) reuse the same in-flight or completed
 *       future, so spamming the same lookup does not re-scan the registry. The cache must be
 *       dropped via {@link #invalidate()} whenever the backing registry mutates.</li>
 *   <li>{@link #coldLookup(LookupParameter...)} — uncached. Always scans the registry on a fresh
 *       async task. Use this for one-shot or non-equatable parameters (e.g. inline lambdas) where
 *       caching would either leak or never hit.</li>
 * </ul>
 * Both leave out recipes that aren't {@link Recipe#isListed() listed} at the time of the call, and any recipe that
 * throws while it is checked, so one broken recipe can't hide the rest.
 */
@CustomLog
public class RecipeResolver<T extends Recipe<?>> {

    private final RecipeRegistry<T> registry;
    private final ConcurrentHashMap<List<LookupParameter>, CompletableFuture<List<T>>> cache = new ConcurrentHashMap<>();
    // Recipes already reported as failing, so a lookup repeated from a menu logs each one once
    private final Set<T> failed = ConcurrentHashMap.newKeySet();
    private static final ExecutorService executor = Executors.newFixedThreadPool(2);
    /**
     * Creates a new recipe resolver.
     * @param registry the backing collection of recipes. Must not be a copy.
     */
    public RecipeResolver(final RecipeRegistry<T> registry) {
        this.registry = registry;
    }

    /**
     * Memoized lookup. Returns a cached future for repeated identical parameter combinations.
     * <p>
     * Async because we're looping through a lot of items and this becomes n*m
     * (n = size of recipes, m = size of parameters). After the first call for a given key, the
     * registry isn't scanned again; only whether each match is still listed is asked again.
     */
    @Contract("null -> fail")
    public final CompletableFuture<LinkedList<T>> lookup(LookupParameter... parameters) {
        Preconditions.checkNotNull(parameters, "Parameters must not be null");
        Preconditions.checkArgument(parameters.length > 0, "At least one parameter must be provided");

        final List<LookupParameter> key = List.of(parameters);
        final CompletableFuture<List<T>> shared = cache.computeIfAbsent(key, k ->
                CompletableFuture.supplyAsync(() -> filter(k), executor));

        // Listing is asked fresh each time, since it can change without the registry changing. The result is a new,
        // mutable LinkedList callers may drain or modify.
        return shared.thenApplyAsync(this::listed, executor);
    }

    /**
     * Uncached lookup. Always schedules a fresh registry scan. Prefer this when parameters cannot
     * be meaningfully cached (e.g. inline lambdas with reference-only equality) or when staleness
     * tolerance is lower than the resolver's invalidation hooks can guarantee.
     */
    @Contract("null -> fail")
    public final CompletableFuture<LinkedList<T>> coldLookup(LookupParameter... parameters) {
        Preconditions.checkNotNull(parameters, "Parameters must not be null");
        Preconditions.checkArgument(parameters.length > 0, "At least one parameter must be provided");

        final List<LookupParameter> key = List.of(parameters);
        return CompletableFuture.supplyAsync(() -> listed(filter(key)), executor);
    }

    private List<T> filter(List<LookupParameter> parameters) {
        return registry.getRecipes().stream()
                .filter(recipe -> accepts(recipe, parameters))
                .toList();
    }

    private boolean accepts(T recipe, List<LookupParameter> parameters) {
        try {
            for (LookupParameter parameter : parameters) {
                if (!parameter.test(recipe)) {
                    return false;
                }
            }
            return true;
        } catch (RuntimeException e) {
            reportFailure(recipe, e);
            return false;
        }
    }

    private LinkedList<T> listed(List<T> recipes) {
        final LinkedList<T> listed = new LinkedList<>();
        for (T recipe : recipes) {
            try {
                if (recipe.isListed()) {
                    listed.add(recipe);
                }
            } catch (RuntimeException e) {
                reportFailure(recipe, e);
            }
        }
        return listed;
    }

    private void reportFailure(T recipe, RuntimeException e) {
        if (failed.add(recipe)) {
            log.error("Recipe {} failed a lookup and is left out of it", recipe, e).submit();
        }
    }

    /**
     * Drops all memoized {@link #lookup} results. Must be called whenever the backing registry's
     * recipe set changes (recipe registered, cleared, or replaced).
     */
    public void invalidate() {
        cache.clear();
    }
}
