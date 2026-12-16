package me.mykindos.betterpvp.champions.champions.skills;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.listeners.RootedSkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillActivationListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillChatListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillLoadoutListener;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillStatListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.interaction.source.ActorChainRegistry;
import org.bukkit.event.Listener;

import java.util.Set;

/**
 * Using skills: the skills themselves, activation, roots, skill stats and skill previews in chat, the chains that run
 * skills on core's interaction system, and the projectiles and prepared arrows those skills have.
 */
public final class SkillsFeature extends BaseFeature {

    private final SkillChainProvider skillChains;
    private final ActorChainRegistry actorChains;

    @Inject
    SkillsFeature(ChampionsSkills skills,
            RootedSkillListener rootedSkillListener,
            SkillChatListener skillChatListener,
            SkillListener skillListener,
            SkillActivationListener skillActivationListener,
            SkillLoadoutListener skillLoadoutListener,
            SkillStatListener skillStatListener,
            SkillChainProvider skillChains,
            SkillCharges skillCharges,
            SkillProjectiles skillProjectiles,
            PreparedArrows preparedArrows,
            ActorChainRegistry actorChains,
            Set<SkillInteraction<?>> interactions) {
        this.skillChains = skillChains;
        this.actorChains = actorChains;
        listen(rootedSkillListener, skillChatListener, skillListener, skillActivationListener, skillLoadoutListener,
                skillStatListener, skillChains, skillProjectiles, preparedArrows, skillCharges);
        listen(skills.getSkills().stream()
                .filter(Listener.class::isInstance)
                .map(Listener.class::cast)
                .toList());
        // What a ported skill still has to hear that no input carries: events about other entities, its projectiles
        // and its items. Each such handler says why it is not an input.
        listen(interactions.stream()
                .filter(Listener.class::isInstance)
                .map(Listener.class::cast)
                .toList());
        tick(skillChains, skillProjectiles, skillCharges);
    }

    @Override
    public void enable() {
        actorChains.register(skillChains);
    }

    @Override
    public void disable() {
        actorChains.unregister(skillChains);
    }

}
