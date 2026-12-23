package me.mykindos.betterpvp.champions.champions.builds.screen;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Value;
import me.mykindos.betterpvp.champions.champions.builds.BuildEdits;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionHandler;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The build menus as dialog screens: the class page ({@code gui/classes.json}), one page per skill slot
 * ({@code gui/build_pick.json}), the build page ({@code gui/build.json}) and the rename prompt
 * ({@code gui/build_rename.json}). An empty build is filled slot by slot, and each pick leads to the next empty slot. A
 * filled build opens on the build page, where changing a skill returns to it after one pick.
 */
@Singleton
public class SkillScreens {

    private static final String CLASSES = BuildPages.NAMESPACE + ":classes";
    private static final String BUILD = BuildPages.NAMESPACE + ":build";
    private static final String PICK = BuildPages.NAMESPACE + ":build_pick";
    private static final String RENAME = "build_rename";

    private final GuiScreens screens;
    private final BuildManager buildManager;
    private final RoleManager roleManager;
    private final BuildPages pages;

    @Inject
    SkillScreens(GuiScreens screens, BuildManager buildManager, RoleManager roleManager, BuildPages pages) {
        this.screens = screens;
        this.buildManager = buildManager;
        this.roleManager = roleManager;
        this.pages = pages;
    }

    /** Opens the build the player wears for their class, or the class page when they have not worn a class yet. */
    public void openClasses(Player player) {
        buildManager.getObject(player.getUniqueId()).ifPresent(builds -> {
            final Visit visit = new Visit(builds, true, null);
            roleManager.getRole(player).or(() -> roleManager.getLastEquippedRole(player))
                    .ifPresentOrElse(role -> openRole(player, visit, role), () -> openClassPage(player, visit));
        });
    }

    /**
     * Opens the builds of one class only, without a way to the other classes.
     *
     * @param extra a button to add to the build page, or null for none
     */
    public void openClass(Player player, Role role, @Nullable BuildExtra extra) {
        buildManager.getObject(player.getUniqueId())
                .ifPresent(builds -> openRole(player, new Visit(builds, false, extra), role));
    }

    private void openClassPage(Player player, Visit visit) {
        screens.open(player, CLASSES, pages.classes(player), bindings(visit));
    }

    private void openRole(Player player, Visit visit, Role role) {
        final RoleBuild worn = visit.getBuilds().getActiveBuild(role);
        if (worn != null) {
            openOrStart(player, visit, worn);
        }
    }

    /** Shows a build, or starts filling it when it is empty. */
    private void openOrStart(Player player, Visit visit, RoleBuild build) {
        final List<SkillType> slots = pages.slots(build.getRole());
        if (BuildPages.isEmpty(build) && !slots.isEmpty()) {
            openPick(player, visit, build, slots.getFirst());
        } else {
            openBuild(player, visit, build);
        }
    }

    private void openBuild(Player player, Visit visit, RoleBuild build) {
        final Map<String, Object> state = pages.build(player, visit.getBuilds(), build);
        final BuildExtra extra = visit.getExtra();
        state.put("tabs", visit.isAllClasses());
        state.put("extra", extra != null);
        state.put("extraIcon", extra == null ? "" : extra.getIcon());
        state.put("extraTip", extra == null ? Component.empty()
                : Translations.render(Translations.component(extra.getTooltip()), player.locale()));
        screens.open(player, BUILD, state, bindings(visit));
    }

    private void openPick(Player player, Visit visit, RoleBuild build, SkillType slot) {
        final Map<String, Object> state = pages.pick(player, build, slot);
        state.put("entry", slot.name());
        state.put("single", BuildPages.skill(build, slot) != null);
        screens.open(player, PICK, state, bindings(visit));
    }

    private Map<String, ActionHandler> bindings(Visit visit) {
        final Map<String, ActionHandler> bindings = new HashMap<>();
        bindings.put("role", context -> {
            openRole(context.getPlayer(), visit, Role.valueOf(String.valueOf(context.arg("role")).toUpperCase()));
            return ActionResult.none();
        });
        bindings.put("classes", context -> {
            openClassPage(context.getPlayer(), visit);
            return ActionResult.none();
        });
        bindings.put("look", context -> look(visit, context));
        bindings.put("equip", context -> equip(visit, context));
        bindings.put("change", context -> {
            openPick(context.getPlayer(), visit, build(visit, context), slot(context.arg("slot")));
            return ActionResult.none();
        });
        bindings.put("extra", context -> {
            final RoleBuild build = build(visit, context);
            screens.close(context.getPlayer());
            visit.getExtra().getAction().accept(context.getPlayer(), build);
            return ActionResult.none();
        });
        bindings.put("step", context -> turnTo(context, build(visit, context), slot(context.arg("slot"))));
        bindings.put("pick", context -> pick(visit, context));
        bindings.put("leave", context -> leave(visit, context));
        bindings.put("rename", context -> {
            final RoleBuild build = build(visit, context);
            final Map<String, Object> state = new HashMap<>(context.getState().asMap());
            state.put("name", build.getName() == null ? "" : build.getName());
            return ActionResult.open(RENAME, state);
        });
        bindings.put("cancel", context -> ActionResult.back());
        bindings.put("save", context -> save(visit, context));
        return bindings;
    }

    private ActionResult look(Visit visit, ActionHandler.Context context) {
        final RoleBuild shown = build(visit, context);
        final RoleBuild build = visit.getBuilds().getBuild(shown.getRole(), number(context.arg("build"))).orElse(shown);
        openOrStart(context.getPlayer(), visit, build);
        return ActionResult.none();
    }

    private ActionResult equip(Visit visit, ActionHandler.Context context) {
        final RoleBuild build = build(visit, context);
        if (BuildEdits.equip(context.getPlayer(), visit.getBuilds(), build.getRole(), build.getId())) {
            SoundEffect.HIGH_PITCH_PLING.play(context.getPlayer());
        }
        return update(pages.build(context.getPlayer(), visit.getBuilds(), build));
    }

    /** Equips the skill, then shows the next empty slot, or the build when none is left or only this slot was opened. */
    private ActionResult pick(Visit visit, ActionHandler.Context context) {
        final Player player = context.getPlayer();
        final RoleBuild build = build(visit, context);
        final SkillType slot = slot(context.getState().get("slot"));
        final Skill skill = pages.skills(build.getRole()).getOrDefault(slot, List.of()).stream()
                .filter(option -> option.getName().equals(context.arg("skill")))
                .findFirst().orElse(null);
        if (skill == null) {
            return ActionResult.none();
        }
        if (!skill.equals(BuildPages.skill(build, slot))) {
            if (!BuildEdits.raise(player, build, skill)) {
                SoundEffect.WRONG_ACTION.play(player);
                return ActionResult.none();
            }
            buildManager.saveSoon(build);
        }
        SoundEffect.HIGH_PITCH_PLING.play(player);
        final SkillType next = context.getState().get("single", false) ? null : nextEmpty(build, slot);
        if (next != null) {
            return turnTo(context, build, next);
        }
        openBuild(player, visit, build);
        return ActionResult.none();
    }

    /** The first empty slot after this one, starting over at the first slot, or null when the build is full. */
    @Nullable
    private SkillType nextEmpty(RoleBuild build, SkillType slot) {
        final List<SkillType> slots = pages.slots(build.getRole());
        for (int step = 1; step < slots.size(); step++) {
            final SkillType next = slots.get((slots.indexOf(slot) + step) % slots.size());
            if (BuildPages.skill(build, next) == null) {
                return next;
            }
        }
        return null;
    }

    private ActionResult turnTo(ActionHandler.Context context, RoleBuild build, SkillType slot) {
        return update(pages.pick(context.getPlayer(), build, slot));
    }

    /** Goes one slot back, or off the page from the slot it was opened on. */
    private ActionResult leave(Visit visit, ActionHandler.Context context) {
        final RoleBuild build = build(visit, context);
        final SkillType slot = slot(context.getState().get("slot"));
        final List<SkillType> slots = pages.slots(build.getRole());
        final int index = slots.indexOf(slot);
        if (index > 0 && slot != slot(context.getState().get("entry"))) {
            return turnTo(context, build, slots.get(index - 1));
        }
        final RoleBuild worn = visit.getBuilds().getActiveBuild(build.getRole());
        final RoleBuild shown = BuildPages.isEmpty(build) && worn != null ? worn : build;
        if (BuildPages.isEmpty(shown) && visit.isAllClasses()) {
            openClassPage(context.getPlayer(), visit);
        } else {
            openBuild(context.getPlayer(), visit, shown);
        }
        return ActionResult.none();
    }

    private ActionResult save(Visit visit, ActionHandler.Context context) {
        final RoleBuild build = build(visit, context);
        final String name = String.valueOf(context.getState().get("name", "")).trim();
        if (!BuildEdits.isValidName(name)) {
            return ActionResult.error("champions.menu.rename.error");
        }
        build.setName(name);
        buildManager.saveSoon(build);
        SoundEffect.HIGH_PITCH_PLING.play(context.getPlayer());
        openBuild(context.getPlayer(), visit, build);
        return ActionResult.none();
    }

    private static ActionResult update(Map<String, Object> fresh) {
        return ActionResult.update(state -> state.asMap().putAll(fresh));
    }

    private static RoleBuild build(Visit visit, ActionHandler.Context context) {
        final Role role = Role.valueOf(String.valueOf(context.getState().get("role")).toUpperCase());
        return visit.getBuilds().getBuild(role, number(context.getState().get("build"))).orElseThrow();
    }

    private static SkillType slot(Object id) {
        return SkillType.valueOf(String.valueOf(id));
    }

    private static int number(Object value) {
        return value instanceof Number number ? number.intValue() : (int) Double.parseDouble(String.valueOf(value));
    }

    /** What stays the same while a player moves between the pages. */
    @Value
    private static class Visit {
        GamerBuilds builds;
        boolean allClasses;
        @Nullable BuildExtra extra;
    }
}
