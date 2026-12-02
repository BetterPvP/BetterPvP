package me.mykindos.betterpvp.champions.champions.skills;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.skills.listeners.RootedSkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillActivationListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillChatListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillLoadoutListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillStatListener;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Using skills: the skills themselves, activation, roots, skill stats and skill previews in chat.
 */
public final class SkillsFeature implements Feature {

    private final List<Listener> listeners = new ArrayList<>();

    @Inject
    SkillsFeature(ChampionsSkills skills,
            RootedSkillListener rootedSkillListener,
            SkillChatListener skillChatListener,
            SkillListener skillListener,
            SkillActivationListener skillActivationListener,
            SkillLoadoutListener skillLoadoutListener,
            SkillStatListener skillStatListener,
            me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionListener skillInteractionListener) {
        listeners.addAll(List.of(rootedSkillListener, skillChatListener, skillListener, skillActivationListener,
                skillLoadoutListener, skillStatListener, skillInteractionListener));
        skills.getSkills().stream()
                .filter(Listener.class::isInstance)
                .map(Listener.class::cast)
                .forEach(listeners::add);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
