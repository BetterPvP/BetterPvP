package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Each skill's own behaviour, for an {@link AugmentSkillOverrides} built in a test: the binding the test made for
 * the skill, else a stand-in that is only for that skill (enough for a skill-specific override, which ignores it).
 */
public final class OwnBindings {

    private OwnBindings() {
    }

    /**
     * @param bindings the bindings the test made, read on each lookup so they may be set after the overrides
     */
    public static @NotNull Function<@NotNull Skill, @Nullable SkillInteractionBinding> of(
            @NotNull Supplier<? extends Collection<? extends SkillInteractionBinding>> bindings) {
        final Map<Skill, SkillInteractionBinding> standIns = new HashMap<>();
        return skill -> {
            for (SkillInteractionBinding binding : bindings.get()) {
                if (binding != null && binding.getSkill() == skill) {
                    return binding;
                }
            }
            return standIns.computeIfAbsent(skill, key -> {
                final SkillInteractionBinding standIn = mock(SkillInteractionBinding.class);
                when(standIn.getSkill()).thenReturn(key);
                return standIn;
            });
        };
    }
}
