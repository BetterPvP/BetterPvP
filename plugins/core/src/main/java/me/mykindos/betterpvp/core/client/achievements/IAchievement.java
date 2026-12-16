package me.mykindos.betterpvp.core.client.achievements;

import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementCompletion;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.achievements.types.Achievement;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.properties.PropertyContainer;
import me.mykindos.betterpvp.core.server.Period;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.ProgressBar;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface IAchievement {

    /**
     * Get the simple name of this achievement
     * @return
     */
    String getName();

    /**
     * Whether this achievement is enabled. Disabled achievements are skipped during stat-update dispatch.
     */
    boolean isEnabled();

    /**
     * Get the watched stats for this achievement. Used by the centralised dispatch to find relevant achievements.
     */
    Set<IStat> getWatchedStats();

    /**
     * Called when a watched stat is updated
     * @param container the {@link StatContainer} being updated
     * @param stat the stat that has changed
     * @param newValue the value that was changed
     * @param oldValue the previous value, {@code null} when there is no previous value
     * @param otherStats the other watched stats for the container, excluding the changed stat
     */
    void onChangeValue(final StatContainer container,
                       final IStat stat,
                       final Long newValue,
                       final @Nullable("Null when no previous value") Long oldValue,
                       final Map<IStat, Long> otherStats);

    /**
     * Entry-point for processing a {@link me.mykindos.betterpvp.core.client.stats.events.StatPropertyUpdateEvent}
     * for this achievement. Mirrors the {@code ignoreCancelled = true} semantics of the Bukkit event handler:
     * cancelled events are silently ignored. Checks whether this achievement is enabled and whether
     * the changed stat matches a watched stat, then reconstructs the effective old value from the
     * event delta and delegates to {@link #onChangeValue}.
     *
     * @param event the stat-property update event to process
     */
    void onPropertyChangeListener(me.mykindos.betterpvp.core.client.stats.events.StatPropertyUpdateEvent event);

    /**
     * Get the {@link AchievementCategory} of this {@link IAchievement}
     * @return the {@link AchievementCategory}
     */
    NamespacedKey getAchievementCategory();

    /**
     * Get the AchievementType of this {@link IAchievement}
     * @return
     */
    StatFilterType getAchievementFilterType();

    /**
     * Get the {@link NamespacedKey} for this achievement
     * @return the {@link NamespacedKey}
     */
    @NotNull
    NamespacedKey getNamespacedKey();

    /**
     * Gets the priority for sorting this achievement in menus
     * <p>Higher priority achievements are displayed first</p>
     * @param container
     * @param period
     * @return
     */
    default int getPriority(final StatContainer container, StatFilterType type, @Nullable("When type is ALL") Period period) {
        return (int) (1_000_000 - (getPercentComplete(container, type, period) * 1_000_000));
    }

    /**
     * Gets the description of this achievement for the specified container
     * For use in UI's
     * @param container the {@link PropertyContainer}
     * @return
     */
    default Description getDescription(final StatContainer container, StatFilterType type, Period period) {
        return Description.builder()
                .icon(getItemProvider(container, type, period))
                .build();
    }

    /**
     * Gets the default item provider for this achievement. By default, uses
     *
     * @param container
     * @param period
     * @return
     */
    default ItemProvider getItemProvider(final StatContainer container, StatFilterType type, @Nullable("When type is ALL") Period period) {
        return ItemView.builder()
                .material(getMaterial(container, type, period))
                .displayName(getDisplayName(container, type, period))
                .lore(getLore(container, type, period))
                .flag(ItemFlag.HIDE_ADDITIONAL_TOOLTIP)
                .flag(ItemFlag.HIDE_ATTRIBUTES)
                .build();

    }

    /**
     * Gets the display name for the item provider,
     * default white getName
     * @param container
     * @param period
     * @return
     */
    default Component getDisplayName(final StatContainer container, StatFilterType type, @Nullable("When type is ALL") Period period) {
        final String nameKey = translationBase() + ".name";
        if (Translations.hasTranslation(nameKey)) {
            return Translations.component(nameKey).color(NamedTextColor.WHITE);
        }
        return Component.text(getName(), NamedTextColor.WHITE);
    }

    /**
     * Base translation key for this achievement, derived from its {@link #getNamespacedKey()}:
     * {@code core.achievement.<namespace>.<key>}. Used for the localized {@code .name} and {@code .desc}
     * (multi-line) keys; when those keys are absent the framework falls back to {@link #getName()} /
     * {@link #getStringDescription}.
     */
    default String translationBase() {
        return "core.achievement." + getNamespacedKey().getNamespace() + "." + getNamespacedKey().getKey();
    }

    /**
     * gets the material for the itemprovider
     * @param container
     * @param period
     * @return
     */
    default Material getMaterial(final StatContainer container, StatFilterType type, Period period) {
        return Material.PAPER;
    }
    /**
     * A helper method, to easily add a description to the lore
     * without duplicating adding the progress and completion component
     * Used in getLore
     * @param container
     * @param period
     * @return
     */
    default List<String> getStringDescription(final StatContainer container, StatFilterType type, Period period) {
        return List.of();
    }

    /**
     * Gets the lore for the itemprovider
     * By default, is getStringDescription, getProgressComponent, getCompletionComponent
     * @param container
     * @param period
     * @return
     */
    default List<Component> getLore(final StatContainer container, StatFilterType type, Period period) {
        final String descBase = translationBase() + ".desc";
        final List<Component> lore = new ArrayList<>();
        if (Translations.hasTranslation(descBase + ".lines")) {
            // Localized, multi-line description (resolved per-viewer at the packet boundary).
            lore.addAll(List.of(Translations.componentLines(descBase)));
        } else {
            lore.addAll(getStringDescription(container, type, period).stream()
                    .map(UtilMessage::deserialize)
                    .toList());
        }
        lore.addAll(this.getProgressComponent(container, type, period));
        lore.addAll(this.getCompletionComponent(container));
        return lore;
    }


    /**
     * For the given {@link PropertyContainer}, calculate how complete this achievement is
     * @param container the {@link PropertyContainer}
     * @return between {@code 0.0f} (no progress) and {@code 1.0f} (completed)
     */
    float getPercentComplete(final StatContainer container, StatFilterType type, @Nullable("When type is ALL") Period period);

    /**
     * Load this {@link IAchievement} from the {@link ExtendedYamlConfiguration config}
     * @param config the {@link ExtendedYamlConfiguration config} for the achievement (expected "achievements")
     * @apiNote It is expected that overrides to this function call the {@code super} function
     * @see IAchievement#loadConfig(String, ExtendedYamlConfiguration)
     */
    default void loadConfig(final ExtendedYamlConfiguration config) {
        loadConfig("", config);
    }

    /**
     *  Load this {@link IAchievement} from the {@link ExtendedYamlConfiguration config} starting at the base path
     * @param basePath the base path terminated by a {@code "."} unless value is {@code ""}
     * @param config the {@link ExtendedYamlConfiguration config} for the achievement (expected "achievements")
     * @apiNote It is expected that overrides to this function call the {@code super} function
     */
    void loadConfig(@NotNull final String basePath, final ExtendedYamlConfiguration config);

    /**
     * Get a progress bar representing the percent complete of this {@link Achievement}
     * @param container the {@link PropertyContainer} this {@link Achievement} is for
     * @return
     */
    default List<Component> getProgressComponent(StatContainer container, StatFilterType type, @Nullable("When type is ALL") Period period) {
        float percentage = getPercentComplete(container, type, period);
        ProgressBar progressBar = ProgressBar.withProgress(percentage);
        return new ArrayList<>(List.of(progressBar.build()));
    }

    List<Component> getCompletionComponent(StatContainer container);

    /**
     * Notify the player of their progress
     * @param container
     * @param audience
     */
    void notifyProgress(final StatContainer container, final Audience audience, final float threshold);
    void notifyComplete(final StatContainer container, final Audience audience);

    /**
     * Given the propertyMap, evaluate how complete this achievement is or would be
     * @param propertyMap
     * @return
     */
    float calculatePercent(final Map<IStat, Long> propertyMap);

    /**
     * Get when this {@link IAchievement} was completed for the {@link PropertyContainer}
     * @param container the {@link PropertyContainer}
     * @return an {@link Optional} of {@link AchievementCompletion} if this achievement has been completed or
     * {@link Optional#empty() empty} if not
     */
    Optional<AchievementCompletion> getAchievementCompletion(final StatContainer container);

    /**
     * Called once by {@link AchievementManager} when it registers this achievement. A second call fails.
     */
    void bind(AchievementManager manager);

    /**
     * Complete this {@link IAchievement} for the given {@link PropertyContainer}
     * @param container the {@link PropertyContainer}
     * @return whether this call completed it, false when it was already completed
     */
    boolean complete(final StatContainer container);

    /**
     * Gives the rewards for this achievement on completion
     * @param container
     */
    void processRewards(final StatContainer container);

    /**
     * Periodically called to catch completions that may have been missed by the event-driven path
     * (e.g. newly registered achievements, or players that already met requirements before the achievement existed).
     * Implementations should provide any forced completion-check logic required for the achievement.
     * @param container the stat container to check
     */
    void forceCheck(final StatContainer container);

    /**
     * Does the logic for whether to call {@link IAchievement#notifyProgress(StatContainer, Audience, float)} and executes it.
     * Callers are expected to pre-compute the percentages so this method does not recompute them.
     * @param container the stat container
     * @param oldPercent the completion percent before the change (0–1)
     * @param newPercent the completion percent after the change (0–1)
     */
    void handleNotify(final StatContainer container, final float oldPercent, final float newPercent);

    /**
     * Does the logic for whether to call {@link IAchievement#notifyComplete(StatContainer, Audience)} and
     * {@link IAchievement#complete(StatContainer)} and executes it.
     * Callers are expected to pre-compute the new percentage so this method does not recompute it.
     * @param container the stat container
     * @param newPercent the completion percent after the change (0–1)
     */
    void handleComplete(final StatContainer container, final float newPercent);
}
