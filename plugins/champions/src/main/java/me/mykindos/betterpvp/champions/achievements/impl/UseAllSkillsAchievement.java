package me.mykindos.betterpvp.champions.achievements.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategories;
import me.mykindos.betterpvp.core.client.achievements.types.NSingleGoalSimpleAchievement;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.client.stats.impl.GenericStat;
import me.mykindos.betterpvp.core.client.stats.impl.champions.ChampionsSkillStat;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.properties.PropertyContainer;
import me.mykindos.betterpvp.core.server.Period;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Singleton
@CustomLog
public class UseAllSkillsAchievement extends NSingleGoalSimpleAchievement {

    @Inject
    UseAllSkillsAchievement(ChampionsSkillManager skillManager) {
        super("Use All Skills", new NamespacedKey("champions", "use_all_skills"),
                AchievementCategories.CHAMPIONS,
                StatFilterType.ALL, 60_000L,
                getAllSkills(skillManager));
    }

    private static GenericStat[] getAllSkills(ChampionsSkillManager skillManager) {
        return skillManager.getObjects().values().stream()
                .filter(Skill::isEnabled)
                // Traits are never equipped, so they can never accrue play time towards this
                .filter(skill -> skill.getType().isSelectable())
                .map(skill ->
                        new GenericStat(ChampionsSkillStat.builder()
                                .action(ChampionsSkillStat.Action.TIME_PLAYED)
                                .skill(skill)
                                .build()
                        )
                )
                .toArray(GenericStat[]::new);
    }

    /**
     * Gets the description of this achievement for the specified container
     * For use in UI's
     *
     * @param container the {@link PropertyContainer}
     * @param period
     * @return
     */
    @Override
    public Description getDescription(StatContainer container, StatFilterType type, Period period) {
        List<Component> lore = new ArrayList<>(
                List.of(
                        Translations.component("champions.achievement.use-all-skills.description").color(NamedTextColor.GRAY)
                ));
        lore.addAll(getRemainingElements(container));
        lore.addAll(this.getProgressComponent(container, type, period));
        lore.addAll(this.getCompletionComponent(container));
        ItemProvider itemProvider = ItemView.builder()
                .material(Material.ENCHANTED_BOOK )
                .displayName(UtilMessage.deserialize("<white>%s", getName()))
                .lore(lore)
                .build();
        return Description.builder()
                .icon(itemProvider)
                .build();
    }

    @Override
    public List<Component> getProgressComponent(StatContainer container, StatFilterType type, @Nullable Period period) {
        int completed = getWatchedStats().stream()
                .filter(stat -> calculateCurrentElementPercent(container, stat) >= 1.0f)
                .map(GenericStat.class::cast)
                .map(GenericStat::getStat)
                .map(ChampionsSkillStat.class::cast)
                .toList()
                .size();
        int total = getWatchedStats().size();
        List<Component> progressComponent = new ArrayList<>(super.getProgressComponent(container, type, period));
        Component bar = progressComponent.getFirst();
        progressComponent.removeFirst();
        progressComponent.addFirst(bar.append(UtilMessage.deserialize(" (<green>%s</green>/<yellow>%s</yellow>)", completed, total)));
        return progressComponent;
    }

    private List<Component> getRemainingElements(StatContainer statContainer) {
        List<ChampionsSkillStat> neededStats = getWatchedStats().stream()
                .filter(stat -> calculateCurrentElementPercent(statContainer, stat) < 1.0f)
                .map(GenericStat.class::cast)
                .map(GenericStat::getStat)
                .map(ChampionsSkillStat.class::cast)
                .toList();
        List<Component> components = new ArrayList<>();
        if (neededStats.isEmpty()) return List.of();
        components.add(Translations.component("champions.achievement.use-all-skills.needed"));
        final int toShow = Math.min(neededStats.size(), 3);
        for (int i = 0; i < toShow; i++) {
            components.add(Component.text(Objects.requireNonNull(neededStats.get(i).getSkillName()), NamedTextColor.WHITE));
        }
        if (neededStats.size() > 3) {
            components.add(UtilMessage.deserialize("<white>+<green>%s", neededStats.size() - toShow));
        }
        return components;
    }
}
