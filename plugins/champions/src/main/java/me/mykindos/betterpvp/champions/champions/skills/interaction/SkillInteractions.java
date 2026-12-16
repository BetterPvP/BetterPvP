package me.mykindos.betterpvp.champions.champions.skills.interaction;

import com.google.common.base.Suppliers;
import dagger.Lazy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Each skill's own {@link SkillInteraction}, as its role's module binds it, looked up by skill.
 * <p>
 * The bound set is read when first asked, not when this is built: interactions take services, such as
 * {@link RunningSkills} and the stat lookup, that read this, so every reader can take this directly.
 */
@Singleton
public final class SkillInteractions {

    private final Supplier<Map<IChampionsSkill, SkillInteraction<?>>> bySkill;

    @Inject
    SkillInteractions(Lazy<Set<SkillInteraction<?>>> bound) {
        this.bySkill = Suppliers.memoize(() -> bySkill(bound.get()));
    }

    private SkillInteractions(@NotNull Map<IChampionsSkill, SkillInteraction<?>> bySkill) {
        this.bySkill = () -> bySkill;
    }

    /**
     * @param interactions the interactions a test bound
     * @return a lookup over them
     */
    public static @NotNull SkillInteractions of(@NotNull Collection<? extends SkillInteraction<?>> interactions) {
        return new SkillInteractions(bySkill(interactions));
    }

    /**
     * @return the skill's own interaction, or null if the skill isn't on the interaction system
     */
    public @Nullable SkillInteraction<?> get(@NotNull IChampionsSkill skill) {
        return bySkill.get().get(skill);
    }

    /**
     * @return whether the skill is on the interaction system
     */
    public boolean contains(@NotNull IChampionsSkill skill) {
        return bySkill.get().containsKey(skill);
    }

    /**
     * Indexes bindings by their skill.
     *
     * @throws IllegalStateException if two are for the same skill, which the chain couldn't choose between
     */
    public static <B extends SkillInteractionBinding> @NotNull Map<IChampionsSkill, B> bySkill(
            @NotNull Collection<? extends B> bindings) {
        final Map<IChampionsSkill, B> bySkill = new HashMap<>();
        for (B binding : bindings) {
            if (bySkill.put(binding.getSkill(), binding) != null) {
                throw new IllegalStateException("Two interactions are bound for " + binding.getSkill().getName());
            }
        }
        return Map.copyOf(bySkill);
    }
}
