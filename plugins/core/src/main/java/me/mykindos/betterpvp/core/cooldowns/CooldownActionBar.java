package me.mykindos.betterpvp.core.cooldowns;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.ProgressBar;
import me.mykindos.betterpvp.core.utilities.model.display.component.TimedComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The action-bar line that counts a cooldown down: one for a single cooldown, or one that follows whichever of an
 * item's sibling cooldowns is soonest ready.
 */
@CustomLog
final class CooldownActionBar {

    private final CooldownLabels labels;

    CooldownActionBar(@NotNull CooldownLabels labels) {
        this.labels = labels;
    }

    /**
     * The line for one cooldown, shown while {@code condition} holds for the gamer, and as recharged once the
     * cooldown is gone.
     */
    TimedComponent single(@NotNull Gamer gamer, @NotNull String ability, double duration,
                          @NotNull Predicate<Gamer> condition,
                          @NotNull Supplier<Optional<? extends Map<String, Cooldown>>> cooldowns) {
        // Shown 1.5 seconds past the cooldown, so the player sees it recharge rather than vanish
        return new TimedComponent(duration + 1.5, false, g -> {
            if (!condition.test(gamer)) {
                return null;
            }

            final Optional<? extends Map<String, Cooldown>> active = cooldowns.get();
            if (active.isEmpty()) {
                return null;
            }

            final Cooldown cooldown = active.get().get(ability);
            return cooldown == null ? recharged(ability) : render(cooldown);
        });
    }

    /**
     * The line for an item with several cooldowns, showing the sibling closest to recharging, and only while the
     * player holds the item with {@code expectedItemKey}.
     */
    TimedComponent siblings(@NotNull Player player, @NotNull String ability, double duration,
                            @NotNull String expectedItemKey, @NotNull List<String> siblingCooldownNames,
                            @NotNull Supplier<Optional<? extends Map<String, Cooldown>>> cooldowns) {
        return new TimedComponent(duration + 1.5, false, g -> {
            // Runs off the main thread, so a failure skips this frame instead of reaching the display loop
            try {
                if (!labels.isHoldingItemWithKey(player, expectedItemKey)) return null;

                final Map<String, Cooldown> active = cooldowns.get().orElse(null);
                if (active == null) return null;

                final Cooldown leastRemaining = findLeastRemaining(active, siblingCooldownNames);
                return leastRemaining == null ? null : render(leastRemaining);
            } catch (Exception ex) {
                log.warn("Sibling action bar provider failed for {} ability={} siblings={}",
                        player.getName(), ability, siblingCooldownNames, ex).submit();
                return null;
            }
        });
    }

    /**
     * The cooldown closest to being recharged among the given names, or {@code null} if none are active. An indexed
     * loop and a primitive minimum, since this runs every action-bar frame.
     */
    static @Nullable Cooldown findLeastRemaining(@NotNull Map<String, Cooldown> cooldowns, @NotNull List<String> names) {
        Cooldown best = null;
        double bestRemaining = Double.POSITIVE_INFINITY;
        for (int i = 0, n = names.size(); i < n; i++) {
            final Cooldown cd = cooldowns.get(names.get(i));
            if (cd == null) continue;
            final double r = cd.getRemaining();
            if (r < bestRemaining) {
                bestRemaining = r;
                best = cd;
            }
        }
        return best;
    }

    static Component render(@NotNull Cooldown cooldown) {
        if (cooldown.getRemaining() <= 0) {
            return recharged(cooldown.getName());
        }

        final Component abilityName = CooldownLabels.displayName(cooldown.getName())
                .decorate(TextDecoration.BOLD)
                .color(NamedTextColor.WHITE);
        final double max = cooldown.getSeconds() / 1000;
        final double progress = Math.min(1f, Math.max(0, (max - cooldown.getRemaining()) / max));
        final TextComponent bar = ProgressBar.withProgress((float) progress).build();
        final double remainingSeconds = Math.max(0.0, cooldown.getRemaining());
        final TextComponent remaining = Component.text(String.format("%.1fs", remainingSeconds))
                .color(NamedTextColor.WHITE);
        return Component.join(JoinConfiguration.separator(Component.space()), abilityName, bar, remaining);
    }

    private static Component recharged(@NotNull String ability) {
        return Component.join(JoinConfiguration.separator(Component.space()),
                CooldownLabels.displayName(ability).decorate(TextDecoration.BOLD).color(NamedTextColor.GREEN),
                Translations.component("core.cooldown.recharged-bar").decorate(TextDecoration.BOLD).color(NamedTextColor.GREEN));
    }
}
