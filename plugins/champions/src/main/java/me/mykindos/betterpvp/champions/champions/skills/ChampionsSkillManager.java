package me.mykindos.betterpvp.champions.champions.skills;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillSelector;
import me.mykindos.betterpvp.champions.champions.skills.traits.Trait;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.manager.Manager;

import java.util.Comparator;
import java.util.List;

@CustomLog
@Singleton
public class ChampionsSkillManager extends Manager<String, Skill> {

    private final Champions champions;
    private final CooldownManager cooldownManager;
    // A provider, because skills depend on ChampionsManager, which depends on this
    private final Provider<ChampionsSkills> skills;

    @Inject
    ChampionsSkillManager(Champions champions, CooldownManager cooldownManager, Provider<ChampionsSkills> skills) {
        this.champions = champions;
        this.cooldownManager = cooldownManager;
        this.skills = skills;
    }

    /**
     * Loads every skill {@link ChampionsSkills} lists. Skills read their own settings, and all are enabled by default.
     */
    public void loadSkills(){
        for (Skill skill : skills.get().getSkills()) {
            addObject(skill.getName(), skill);

            // Register the skill's translatable display name so cooldowns (action bar + chat) localize it
            // instead of showing the raw internal name.
            cooldownManager.registerDisplayName(skill.getName(), skill.getDisplayName());
        }

        log.info("Loaded " + objects.size() + " skills").submit();
        champions.saveConfig();
    }

    public void reloadSkills(){
        getObjects().values().forEach(Skill::reload);
    }

    /**
     * The skills a player of this role can put into a build. Traits are excluded: they belong to the role
     * rather than to a build, so they are never selectable.
     *
     * @param role The role
     * @return The selectable skills for the role
     */
    public List<Skill> getSkillsForRole(Role role) {
        return objects.values().stream()
                .filter(skill -> skill.getType().isSelectable())
                .filter(skill -> skill.getClassType() == role || skill.getType() == SkillType.GLOBAL)
                .toList();
    }

    /**
     * Every loaded skill the selector matches, for example the skills an augment can modify.
     *
     * @param selector which skills to keep, by tag, slot and role
     * @return the matching skills
     */
    public List<Skill> getSkills(SkillSelector selector) {
        return objects.values().stream().filter(selector).toList();
    }

    /**
     * The traits innately held by every player of this role, in a stable display order.
     *
     * @param role The role
     * @return The enabled traits for the role
     */
    public List<Trait> getTraitsForRole(Role role) {
        return objects.values().stream()
                .filter(Trait.class::isInstance)
                .map(Trait.class::cast)
                .filter(trait -> trait.getClassType() == role)
                .filter(Trait::isEnabled)
                .sorted(Comparator.comparing(Trait::getName))
                .toList();
    }

}
