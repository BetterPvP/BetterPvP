package me.mykindos.betterpvp.champions.champions.skills;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.skills.listeners.RootedSkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillActivationListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillChatListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillLoadoutListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillStatListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import org.bukkit.event.Listener;

/**
 * Using skills: the skills themselves, activation, roots, skill stats and skill previews in chat.
 */
public final class SkillsFeature extends BaseFeature {

    @Inject
    SkillsFeature(ChampionsSkills skills,
            RootedSkillListener rootedSkillListener,
            SkillChatListener skillChatListener,
            SkillListener skillListener,
            SkillActivationListener skillActivationListener,
            SkillLoadoutListener skillLoadoutListener,
            SkillStatListener skillStatListener) {
        listen(rootedSkillListener, skillChatListener, skillListener, skillActivationListener, skillLoadoutListener,
                skillStatListener);
        listen(skills.getSkills().stream()
                .filter(Listener.class::isInstance)
                .map(Listener.class::cast)
                .toList());
    }

}
