package me.mykindos.betterpvp.champions.champions.builds.screen;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.traits.Trait;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentResolver;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The full details of skills and traits, shown on hover in the build menus. */
@Singleton
class SkillTips {

    private final AugmentResolver augments;
    private final AugmentSkillOverrides overrides;

    @Inject
    SkillTips(AugmentResolver augments, AugmentSkillOverrides overrides) {
        this.augments = augments;
        this.overrides = overrides;
    }

    /**
     * A skill as {@code viewer} sees it. For a skill in their active build it shows the augments that affect
     * it right now: the boosted level, values with their modifiers, and, when a behaviour override rewrites the skill,
     * the override's description in place of the skill's own.
     */
    Component skill(Skill skill, Player viewer) {
        final Locale locale = viewer.locale();
        final AugmentContext applying = augments.getAugments(viewer, skill);
        final Optional<AugmentContext.ActiveAugment> override = applying.isEmpty()
                ? Optional.empty()
                : overrides.getWinner(viewer, skill);

        final List<Component> lines = new ArrayList<>();
        Component name = skill.getDisplayName().color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD);
        if (override.isPresent()) {
            name = name.append(Component.space()).append(Translations.component("champions.menu.skill.overridden")
                    .color(override.get().tier().getRarity().getColor()).decoration(TextDecoration.BOLD, false));
        }
        lines.add(name);
        if (skill.getTags() != null) {
            lines.add(skill.getTags());
        }

        final int buildLevel = skill.getBuildLevel(viewer);
        final int bonusLevels = buildLevel > 0 ? skill.getBonusLevels(viewer) : 0;
        final int augmentLevels = Math.min(bonusLevels, applying.bonusLevels());
        if (augmentLevels > 0) {
            lines.add(Translations.component("champions.menu.skill.augment-level",
                    Component.text(buildLevel + bonusLevels, NamedTextColor.GREEN),
                    Component.text(augmentLevels, NamedTextColor.GREEN)).color(NamedTextColor.GRAY));
        }
        lines.add(Component.empty());

        if (override.isPresent()) {
            final SkillAugmentTier tier = override.get().tier();
            lines.add(Translations.component("champions.menu.skill.overridden-by",
                    tier.getSocketedName().color(tier.getRarity().getColor())).color(NamedTextColor.GRAY));
            tier.getEffectLines().forEach(lines::add);
        } else {
            final int level = Math.max(1, buildLevel + bonusLevels);
            Arrays.stream(skill.getDescription(viewer, level)).map(line -> line.colorIfAbsent(NamedTextColor.GRAY)).forEach(lines::add);
        }

        if (!applying.isEmpty()) {
            lines.add(Component.empty());
            lines.add(Translations.component("champions.menu.skill.augments").color(NamedTextColor.GRAY));
            for (AugmentContext.ActiveAugment active : applying.augments()) {
                Component entry = Component.text("- ", NamedTextColor.DARK_GRAY)
                        .append(active.tier().getSocketedName().color(active.tier().getRarity().getColor()));
                if (active.copies() > 1) {
                    entry = entry.append(Component.text(" ×" + active.copies(), NamedTextColor.WHITE));
                }
                lines.add(entry);
            }
        }
        return Translations.render(Component.join(JoinConfiguration.newlines(), lines), locale);
    }

    Component trait(Trait trait, Locale locale) {
        final List<Component> lines = new ArrayList<>();
        lines.add(trait.getDisplayName().color(NamedTextColor.LIGHT_PURPLE).decorate(TextDecoration.BOLD));
        lines.add(Translations.component("champions.menu.trait.innate").color(NamedTextColor.GRAY));
        lines.add(Component.empty());
        Arrays.stream(trait.getDescription(trait.getTraitLevel())).map(line -> line.colorIfAbsent(NamedTextColor.GRAY)).forEach(lines::add);
        return Translations.render(Component.join(JoinConfiguration.newlines(), lines), locale);
    }
}
