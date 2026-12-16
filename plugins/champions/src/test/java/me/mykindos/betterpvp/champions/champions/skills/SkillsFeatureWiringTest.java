package me.mykindos.betterpvp.champions.champions.skills;

import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.listeners.RootedSkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillActivationListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillChatListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillLoadoutListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillStatListener;
import me.mykindos.betterpvp.core.interaction.source.ActorChainRegistry;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Each skill listener is registered once, and no handler is declared twice. */
@DisplayName("Registering the skill listeners")
class SkillsFeatureWiringTest {

    @Test
    @DisplayName("the feature registers each skill listener once")
    void eachListenerOnce() {
        final ChampionsSkills skills = mock(ChampionsSkills.class);
        when(skills.getSkills()).thenReturn(new ArrayList<>());
        final SkillListener use = mock(SkillListener.class);
        final SkillActivationListener activation = mock(SkillActivationListener.class);
        final SkillLoadoutListener loadout = mock(SkillLoadoutListener.class);

        final List<Listener> registered = new ArrayList<>(new SkillsFeature(skills, mock(RootedSkillListener.class),
                mock(SkillChatListener.class), use, activation, loadout, mock(SkillStatListener.class),
                mock(SkillChainProvider.class), mock(SkillCharges.class), mock(SkillProjectiles.class), mock(PreparedArrows.class),
                new ActorChainRegistry(),
                Set.of()).listeners());

        for (Listener listener : List.of(use, activation, loadout)) {
            assertEquals(1, registered.stream().filter(listener::equals).count(),
                    listener.getClass().getSimpleName() + " is not registered exactly once");
        }
    }

    @Test
    @DisplayName("between them the skill listeners declare each handler once")
    void eachHandlerOnce() {
        final List<String> handlers = new ArrayList<>();
        for (Class<?> listener : List.of(SkillListener.class, SkillActivationListener.class,
                SkillLoadoutListener.class)) {
            for (Method method : listener.getDeclaredMethods()) {
                if (method.isAnnotationPresent(EventHandler.class)) {
                    handlers.add(method.getName() + "(" + method.getParameterTypes()[0].getSimpleName() + ")");
                }
            }
        }
        assertEquals(new HashSet<>(handlers).size(), handlers.size(), "A handler is declared twice: " + handlers);
        // Thirteen handlers: four in SkillListener, two in SkillActivationListener and seven in SkillLoadoutListener
        assertEquals(13, handlers.size(), "Unexpected handlers: " + handlers);
    }
}
