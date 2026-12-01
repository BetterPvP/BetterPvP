package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveRegistry;
import me.mykindos.betterpvp.core.world.site.Presence;

/**
 * Core services of the world lane (worlds, scenes, quests and their content) that Guice still builds, which
 * {@link CoreComponent} takes from Guice. Each lane adds its own here, one default method per service in type-name
 * order, and removes it when the service moves to Dagger.
 */
public interface GuiceOwnedWorld {

    /** Core's Guice injector's instance of {@code type}. */
    <T> T guiceInstance(Class<T> type);

    default Presence presence() {
        return guiceInstance(Presence.class);
    }

    default QuestPrimitiveRegistry questPrimitiveRegistry() {
        return guiceInstance(QuestPrimitiveRegistry.class);
    }

}
