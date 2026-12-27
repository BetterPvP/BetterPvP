package me.mykindos.betterpvp.clans.world.camp.hall;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.camp.menu.ConstructionMenu;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionHandler;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.world.construction.ConstructionChecks;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The Great Hall menu as dialog screens: a start page ({@code gui/hall_start.json}) that leads to the camp's resources
 * ({@code gui/hall_resources.json}), what it can build ({@code gui/hall_build.json}) and its settlers
 * ({@code gui/hall_settlers.json}). Every page leads back to the start page.
 */
@Singleton
class HallScreens {

    private static final String START = "clans:hall_start";
    private static final String RESOURCES = "clans:hall_resources";
    private static final String BUILD = "clans:hall_build";
    private static final String SETTLERS = "clans:hall_settlers";

    private final GuiScreens screens;
    private final HallPages pages;
    private final CampStructures structures;
    private final ConstructionChecks checks;
    private final BlueprintSessions blueprints;

    @Inject
    HallScreens(@NotNull GuiScreens screens, @NotNull HallPages pages, @NotNull CampStructures structures,
                @NotNull ConstructionChecks checks, @NotNull BlueprintSessions blueprints) {
        this.screens = screens;
        this.pages = pages;
        this.structures = structures;
        this.checks = checks;
        this.blueprints = blueprints;
    }

    void openStart(@NotNull Player player, @NotNull SiteKey camp) {
        screens.open(player, START, Map.of(), bindings(camp));
    }

    private void openBuild(@NotNull Player player, @NotNull SiteKey camp, int page) {
        screens.open(player, BUILD, pages.build(player, camp, page), bindings(camp));
    }

    private void openSettlers(@NotNull Player player, @NotNull SiteKey camp, int page) {
        screens.open(player, SETTLERS, pages.settlers(player, camp, page), bindings(camp));
    }

    private @NotNull Map<String, ActionHandler> bindings(@NotNull SiteKey camp) {
        return Map.of(
                "start", context -> {
                    openStart(context.getPlayer(), camp);
                    return ActionResult.none();
                },
                "resources", context -> {
                    screens.open(context.getPlayer(), RESOURCES, pages.resources(camp), bindings(camp));
                    return ActionResult.none();
                },
                "build", context -> {
                    openBuild(context.getPlayer(), camp, 1);
                    return ActionResult.none();
                },
                "settlers", context -> {
                    openSettlers(context.getPlayer(), camp, 1);
                    return ActionResult.none();
                },
                "previous", context -> turnSettlers(context, camp, -1),
                "next", context -> turnSettlers(context, camp, 1),
                "previous_structures", context -> turnStructures(context, camp, -1),
                "next_structures", context -> turnStructures(context, camp, 1),
                "blueprint", context -> blueprint(context, camp));
    }

    private @NotNull ActionResult turnSettlers(@NotNull ActionHandler.Context context, @NotNull SiteKey camp, int by) {
        openSettlers(context.getPlayer(), camp, page(context) + by);
        return ActionResult.none();
    }

    private @NotNull ActionResult turnStructures(@NotNull ActionHandler.Context context, @NotNull SiteKey camp, int by) {
        openBuild(context.getPlayer(), camp, page(context) + by);
        return ActionResult.none();
    }

    private static int page(@NotNull ActionHandler.Context context) {
        return ((Number) context.getState().get("page")).intValue();
    }

    private @NotNull ActionResult blueprint(@NotNull ActionHandler.Context context, @NotNull SiteKey camp) {
        final Player player = context.getPlayer();
        final boolean given = structures.find(String.valueOf(context.arg("structure")))
                .filter(structure -> ConstructionMenu.giveBlueprint(player, camp, structure, checks, blueprints))
                .isPresent();
        if (given) {
            return ActionResult.close();
        }
        // What the camp can build changed since the page opened, so show why it can't now.
        openBuild(player, camp, page(context));
        return ActionResult.none();
    }
}
