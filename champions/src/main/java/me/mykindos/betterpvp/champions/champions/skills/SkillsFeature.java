package me.mykindos.betterpvp.champions.champions.skills;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.skills.listeners.RootedSkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillChatListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillStatListener;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Using skills: activation, roots, skill stats and skill previews in chat.
 */
public final class SkillsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    SkillsFeature(RootedSkillListener rootedSkillListener,
            SkillChatListener skillChatListener,
            SkillListener skillListener,
            SkillStatListener skillStatListener) {
        this.listeners = List.of(rootedSkillListener, skillChatListener, skillListener, skillStatListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
