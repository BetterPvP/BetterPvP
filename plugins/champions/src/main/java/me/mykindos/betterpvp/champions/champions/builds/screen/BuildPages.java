package me.mykindos.betterpvp.champions.champions.builds.screen;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.traits.Trait;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.TextWrap;
import me.mykindos.betterpvp.core.utilities.Resources;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/** What each page of the build menus shows: the state its screen file reads, in the player's language. */
@Singleton
class BuildPages {

    static final String NAMESPACE = "champions";

    /** The slots in the order a new build fills them. */
    private static final List<SkillType> SLOTS = List.of(SkillType.SWORD, SkillType.AXE, SkillType.BOW,
            SkillType.PASSIVE_A, SkillType.PASSIVE_B, SkillType.GLOBAL);
    private static final List<SkillType> PASSIVES = List.of(SkillType.PASSIVE_A, SkillType.PASSIVE_B, SkillType.GLOBAL);
    /** Classes in the order they stand on the class page: those that share a tag stand together. */
    private static final List<Role> ROLES = List.of(Role.KNIGHT, Role.BRUTE, Role.ASSASSIN, Role.RANGER, Role.MAGE, Role.WARLOCK);
    private static final int BUILDS = 4;
    private static final int MAX_TRAITS = 3;
    /** Room for a skill's name beside its icon on a shelf. */
    private static final int SHELF_NAME_WIDTH = 78;
    /** Room for a skill's name beside its icon on a card. */
    private static final int CARD_NAME_WIDTH = 82;
    /** Room for a tag under a class's name. */
    private static final int TAG_WIDTH = 62;
    private static final String SKILL_ICONS = "menu/gui/classes/skills/";

    private final GuiScreens screens;
    private final ChampionsSkillManager skillManager;
    private final SkillTips tips;

    @Inject
    BuildPages(GuiScreens screens, ChampionsSkillManager skillManager, SkillTips tips) {
        this.screens = screens;
        this.skillManager = skillManager;
        this.tips = tips;
    }

    /** The slots a role has skills for, in the order a new build fills them. */
    List<SkillType> slots(Role role) {
        return SLOTS.stream().filter(skills(role)::containsKey).toList();
    }

    /** The skills a role can slot, by slot, sorted by name. */
    Map<SkillType, List<Skill>> skills(Role role) {
        final Map<SkillType, List<Skill>> bySlot = new EnumMap<>(SkillType.class);
        skillManager.getSkillsForRole(role).stream()
                .filter(skill -> skill.getType() != null && skill.isEnabled())
                .sorted(Comparator.comparing(Skill::getName))
                .forEach(skill -> bySlot.computeIfAbsent(skill.getType(), type -> new ArrayList<>()).add(skill));
        return bySlot;
    }

    Map<String, Object> classes(Player player) {
        final Locale locale = player.locale();
        return Map.of("roles", ROLES.stream().map(role -> {
            final String id = role.name().toLowerCase();
            final List<Map<String, Object>> traits = traits(role, locale);
            final Component own = text("champions.menu.class." + id + ".tag.2", locale);
            return Map.<String, Object>of(
                    "id", id,
                    "name", render(role.getDisplayName(), locale),
                    "shared", text("champions.menu.class." + id + ".tag.1", locale),
                    "own", own,
                    "long", wraps(own, TAG_WIDTH, locale),
                    "traits", traits,
                    "traitCount", traits.size());
        }).toList());
    }

    Map<String, Object> build(Player player, GamerBuilds builds, RoleBuild build) {
        final Locale locale = player.locale();
        final Role role = build.getRole();
        final RoleBuild worn = builds.getActiveBuild(role);
        final List<SkillType> slots = slots(role);
        final List<Map<String, Object>> traits = traits(role, locale);
        final Map<String, Object> state = new HashMap<>();
        state.put("role", role.name().toLowerCase());
        state.put("build", build.getId());
        state.put("name", name(build, locale));
        state.put("worn", build == worn);
        state.put("bow", slots.contains(SkillType.BOW));
        state.put("traits", traits);
        state.put("traitCount", traits.size());
        state.put("weapons", slots.stream().filter(slot -> !PASSIVES.contains(slot)).map(slot -> shelf(build, slot, player)).toList());
        state.put("passives", slots.stream().filter(PASSIVES::contains).map(slot -> shelf(build, slot, player)).toList());
        state.put("coins", IntStream.rangeClosed(1, BUILDS).mapToObj(id -> builds.getBuild(role, id)).flatMap(Optional::stream).map(coin -> {
            final String face = coin == worn ? "on" : isEmpty(coin) ? "empty" : "set";
            return Map.<String, Object>of(
                    "id", coin.getId(),
                    "name", name(coin, locale),
                    "icon", "armoury/coin_" + coin.getId() + "_" + face,
                    "looked", coin == build && coin != worn);
        }).toList());
        return state;
    }

    private Map<String, Object> shelf(RoleBuild build, SkillType slot, Player player) {
        final Locale locale = player.locale();
        final Skill skill = skill(build, slot);
        final Component name = skill == null ? Component.empty() : render(skill.getDisplayName(), locale);
        return Map.of(
                "type", slot.name(),
                "label", text("champions.menu.editor.slot." + slot.name().toLowerCase(), locale),
                "filled", skill != null,
                "icon", skill == null ? "builds/empty_" + slot.name().toLowerCase() : icon(skill, slot),
                "tip", skill == null ? text("champions.menu.pick." + slot.name().toLowerCase(), locale) : tips.skill(skill, player),
                "name", name,
                "long", wraps(name, SHELF_NAME_WIDTH, locale));
    }

    /** Whether a name takes two lines in the menu font, which moves it up to stay in the middle of its icon. */
    private static boolean wraps(Component name, int width, Locale locale) {
        return TextWrap.lines(name.font(Resources.Font.UI), width, 0, locale).size() > 1;
    }

    Map<String, Object> pick(Player player, RoleBuild build, SkillType slot) {
        final Locale locale = player.locale();
        final List<SkillType> slots = slots(build.getRole());
        final Map<String, Object> state = new HashMap<>();
        state.put("role", build.getRole().name().toLowerCase());
        state.put("build", build.getId());
        state.put("slot", slot.name());
        state.put("title", text("champions.menu.pick." + slot.name().toLowerCase(), locale));
        state.put("step", slots.indexOf(slot) + 1);
        state.put("count", slots.size());
        state.put("steps", slots.stream().map(type -> {
            final Skill skill = skill(build, type);
            return Map.<String, Object>of(
                    "type", type.name(),
                    "icon", skill == null ? "builds/empty_small_" + type.name().toLowerCase() : icon(skill, type),
                    "current", type == slot);
        }).toList());
        final Skill equipped = skill(build, slot);
        final List<Map<String, Object>> options = skills(build.getRole()).getOrDefault(slot, List.of()).stream()
                .map(skill -> {
                    final Component name = render(skill.getDisplayName(), locale);
                    return Map.<String, Object>of(
                            "id", skill.getName(),
                            "icon", icon(skill, slot),
                            "name", name,
                            "long", wraps(name, CARD_NAME_WIDTH, locale),
                            "summary", render(skill.getSummary(), locale),
                            "tip", tips.skill(skill, player),
                            "equipped", skill.equals(equipped));
                })
                .toList();
        final int row = Math.min(3, options.size());
        state.put("options", options);
        state.put("optionCount", options.size());
        state.put("row1", options.subList(0, row));
        state.put("row2", options.subList(row, options.size()));
        return state;
    }

    private List<Map<String, Object>> traits(Role role, Locale locale) {
        return skillManager.getTraitsForRole(role).stream()
                .filter(trait -> screens.hasSprite(NAMESPACE, badge(trait, ""), 22, 22))
                .limit(MAX_TRAITS)
                .map(trait -> Map.<String, Object>of(
                        "icon", badge(trait, ""),
                        "small", badge(trait, "small_"),
                        "tip", tips.trait(trait, locale)))
                .toList();
    }

    private static String badge(Trait trait, String size) {
        return "builds/trait_" + size + trait.getIcon().value().substring(SKILL_ICONS.length());
    }

    /** The icon a skill draws with, or its slot's placeholder when the pack has no icon for it yet. */
    private String icon(Skill skill, SkillType slot) {
        final String own = skill.getIcon().value();
        if (screens.hasSprite(NAMESPACE, own, 16, 16)) {
            return own;
        }
        return SKILL_ICONS + switch (slot) {
            case SWORD -> "sword_placeholder";
            case AXE -> "axe_placeholder";
            case BOW -> "bow_placeholder";
            case PASSIVE_B -> "passive_b_placeholder";
            case GLOBAL -> "global_passive_placeholder";
            default -> "passive_a_placeholder";
        };
    }

    static boolean isEmpty(RoleBuild build) {
        return build.getActiveSkills().isEmpty();
    }

    @Nullable
    static Skill skill(RoleBuild build, SkillType slot) {
        final BuildSkill slotted = build.getBuildSkill(slot);
        return slotted == null ? null : slotted.getSkill();
    }

    private static Component name(RoleBuild build, Locale locale) {
        return build.getName() == null
                ? render(Translations.component("champions.menu.build.button.name", Component.text(build.getId())), locale)
                : Component.text(build.getName());
    }

    private static Component text(String key, Locale locale) {
        return render(Translations.component(key), locale);
    }

    private static Component render(Component component, Locale locale) {
        return Translations.render(component, locale);
    }
}
