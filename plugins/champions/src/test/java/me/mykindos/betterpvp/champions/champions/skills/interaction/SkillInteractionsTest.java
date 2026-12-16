package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Each skill's own interaction, looked up by skill")
class SkillInteractionsTest {

    private final Skill leap = skill("Leap");
    private final Skill blink = skill("Blink");

    @Test
    @DisplayName("finds a skill's interaction, and none for a skill that isn't on interactions")
    void lookup() {
        final SkillInteraction<?> leapInteraction = interaction(leap);
        final SkillInteractions interactions = SkillInteractions.of(List.of(leapInteraction));

        assertSame(leapInteraction, interactions.get(leap));
        assertTrue(interactions.contains(leap));
        assertNull(interactions.get(blink));
        assertFalse(interactions.contains(blink));
    }

    @Test
    @DisplayName("a skill can only be bound once")
    void oneInteractionPerSkill() {
        assertThrows(IllegalStateException.class,
                () -> SkillInteractions.of(List.of(interaction(leap), interaction(leap))));
    }

    @Test
    @DisplayName("reads the bound set when first asked, and only once")
    void readsTheSetLazily() {
        final AtomicInteger reads = new AtomicInteger();
        final Set<SkillInteraction<?>> bound = Set.of(interaction(leap), interaction(blink));
        final SkillInteractions interactions = new SkillInteractions(() -> {
            reads.incrementAndGet();
            return bound;
        });

        assertEquals(0, reads.get(), "interactions take services that read this, so building it reads nothing");
        assertTrue(interactions.contains(leap));
        assertTrue(interactions.contains(blink));
        assertEquals(1, reads.get());
    }

    private static Skill skill(String name) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(name);
        return skill;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static SkillInteraction<?> interaction(Skill skill) {
        final SkillInteraction interaction = mock(SkillInteraction.class);
        when(interaction.getSkill()).thenReturn(skill);
        return interaction;
    }
}
