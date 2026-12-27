package me.mykindos.betterpvp.clans.world.camp.hall;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampConfig;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.resource.CampResources;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceKind;
import me.mykindos.betterpvp.clans.world.camp.settler.CampSettlers;
import me.mykindos.betterpvp.clans.world.camp.settler.SettlerConfig;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructure;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.world.construction.ConstructionChecks;
import me.mykindos.betterpvp.core.world.construction.StructureBuild;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerState;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** What each page of the Great Hall menu shows: the state its screen file reads, in the player's language. */
@Singleton
class HallPages {

    /** How many structures the Build page's art has cards for. */
    private static final int CARDS = 2;
    /** How many costs fit side by side on a card. The rest go beside the time. */
    private static final int COSTS_IN_ROW = 2;
    private static final int ROW = 4;
    private static final int PLACES = 2 * ROW;
    private static final TextColor NAME = TextColor.color(0xFAB854);
    private static final TextColor MUTED = TextColor.color(0xB8A28C);
    private static final String SHADOWS = "betterpvp:entity/portrait/";
    private static final String SKINS = "modelengine:entity/models/";

    private final CampStore store;
    private final CampResources resources;
    private final CampConfig campConfig;
    private final CampStructures structures;
    private final ConstructionChecks checks;
    private final CampSettlers settlers;
    private final SettlerConfig settlerConfig;

    @Inject
    HallPages(@NotNull CampStore store, @NotNull CampResources resources, @NotNull CampConfig campConfig,
              @NotNull CampStructures structures, @NotNull ConstructionChecks checks, @NotNull CampSettlers settlers,
              @NotNull SettlerConfig settlerConfig) {
        this.store = store;
        this.resources = resources;
        this.campConfig = campConfig;
        this.structures = structures;
        this.checks = checks;
        this.settlers = settlers;
        this.settlerConfig = settlerConfig;
    }

    @NotNull Map<String, Object> resources(@NotNull SiteKey key) {
        final Camp camp = camp(key);
        final int stored = resources.total(camp);
        final int capacity = resources.capacity(camp);
        final Map<String, Object> state = new HashMap<>();
        for (ResourceKind kind : ResourceKind.values()) {
            state.put(kind.id(), camp.getResource(kind.id()));
        }
        state.put("stored", stored);
        state.put("capacity", capacity);
        state.put("full", stored > 0 && stored >= capacity);
        return state;
    }

    /** One page of what a clan builds itself, which is everything it can also demolish. */
    @NotNull Map<String, Object> build(@NotNull Player player, @NotNull SiteKey key, int page) {
        final List<CampStructure> buildable = structures.all().stream()
                .filter(structure -> structure.getFlags().isDemolishable()).toList();
        final int pages = Math.max(1, Math.ceilDiv(buildable.size(), CARDS));
        final int shown = Math.clamp(page, 1, pages);
        return Map.of(
                "structures", buildable.stream().skip((shown - 1L) * CARDS).limit(CARDS)
                        .map(structure -> structure(player, key, structure)).toList(),
                "page", shown,
                "pages", pages);
    }

    private @NotNull Map<String, Object> structure(@NotNull Player player, @NotNull SiteKey key,
                                                   @NotNull CampStructure structure) {
        final Locale locale = player.locale();
        final StructureBuild build = structure.getBuild();
        final Optional<Component> problem = checks.unavailable(player, key, structure);
        final Camp camp = camp(key);
        final List<Map<String, Object>> costs = Stream.of(ResourceKind.values())
                .filter(kind -> build.getCost().get(kind.id()) > 0)
                .map(kind -> Map.<String, Object>of(
                        "icon", "hall/" + kind.id() + "_small",
                        "amount", build.getCost().get(kind.id()),
                        "short", camp.getResource(kind.id()) < build.getCost().get(kind.id())))
                .toList();
        return Map.of(
                "id", structure.getId(),
                "name", render(structure.getDisplayName(), locale),
                "costs", costs.stream().limit(COSTS_IN_ROW).toList(),
                "more_costs", costs.stream().skip(COSTS_IN_ROW).toList(),
                "time", render(Translations.component("clans.camp.hall.build.minutes",
                        Component.text(build.getTime().toMinutes())), locale),
                "ready", problem.isEmpty(),
                "tip", structureTip(key, structure, build, problem.orElse(null), locale));
    }

    private @NotNull Component structureTip(@NotNull SiteKey key, @NotNull CampStructure structure,
                                            @NotNull StructureBuild build, @Nullable Component problem,
                                            @NotNull Locale locale) {
        final long free = settlers.roster(key).orElseGet(Roster::new).inState(SettlerState.IDLE).stream()
                .filter(Settler::isWorker).count();
        final List<Component> lines = new ArrayList<>();
        lines.add(structure.getDisplayName().color(NAME));
        lines.add(structure.getDescription().color(NamedTextColor.WHITE));
        if (structure.getId().equals(CampStructures.WORKSHOP)) {
            lines.add(muted("clans.camp.hall.build.worker_limit",
                    Component.text(settlerConfig.getWorkshopWorkers())));
        } else if (structure.getId().equals(CampStructures.STOREHOUSE)) {
            lines.add(muted("clans.camp.hall.build.chest_storage", Component.text(campConfig.getChestCapacity())));
        }
        lines.add(muted("clans.camp.hall.build.workers", Component.text(build.getWorkers()), Component.text(free)));
        if (problem != null) {
            lines.add(problem);
        }
        return lines(lines, locale);
    }

    /** One page of the camp's places: its settlers, then the empty ones. */
    @NotNull Map<String, Object> settlers(@NotNull Player player, @NotNull SiteKey key, int page) {
        final Locale locale = player.locale();
        final List<Settler> living = settlers.roster(key).orElseGet(Roster::new).getSettlers();
        final int cap = settlers.populationCap(key);
        final int places = Math.max(living.size(), cap);
        final int pages = Math.max(1, Math.ceilDiv(places, PLACES));
        final int shown = Math.clamp(page, 1, pages);

        final List<Map<String, Object>> entries = new ArrayList<>();
        for (int index = (shown - 1) * PLACES; index < Math.min(places, shown * PLACES); index++) {
            if (index < living.size()) {
                entries.add(settler(key, living.get(index), locale));
            } else {
                entries.add(empty(locale));
            }
        }
        final int row = Math.min(ROW, entries.size());
        return Map.of(
                "count", living.size(),
                "cap", cap,
                "page", shown,
                "pages", pages,
                "row1", entries.subList(0, row),
                "row2", entries.subList(row, entries.size()));
    }

    private @NotNull Map<String, Object> settler(@NotNull SiteKey key, @NotNull Settler settler, @NotNull Locale locale) {
        final TextColor color = settler.getRarity().getColor();
        final List<Component> lines = new ArrayList<>();
        lines.add(Component.text(settler.getName(), color));
        lines.add(Translations.component("clans.camp.hall.settlers.who", settler.getRarity().displayName().color(NamedTextColor.WHITE),
                settler.getKind().displayName()).color(NamedTextColor.WHITE));
        if (settler.getHistory() != null) {
            lines.add(muted(settler.getHistory(),
                    settler.getHistoryArgs().stream().map(Component::text).toArray(ComponentLike[]::new)));
        }
        if (settler.isWorker()) {
            lines.add(Translations.component("clans.camp.hall.settlers.strength",
                    Component.text(String.valueOf(settlerConfig.getCrewNumbers().strength(settler.getRarity()))))
                    .color(NamedTextColor.WHITE));
        }
        final String skin = settlers.look(key, settler).getSkin();
        return Map.of(
                "kind", "settler",
                "name", Component.text(settler.getName().split(" ")[0], color),
                "skin", skin == null ? SHADOWS + "empty" : SKINS + settlerConfig.portrait(skin),
                "tip", lines(lines, locale));
    }

    private static @NotNull Map<String, Object> empty(@NotNull Locale locale) {
        final Component name = Translations.component("clans.camp.hall.settlers.empty.name").color(MUTED);
        return Map.of(
                "kind", "empty",
                "name", render(name, locale),
                "skin", SHADOWS + "empty",
                "tip", lines(List.of(name, muted("clans.camp.hall.settlers.empty.tip")), locale));
    }

    private @NotNull Camp camp(@NotNull SiteKey key) {
        return store.cached(key.getOwnerId()).orElseGet(Camp::new);
    }

    private static @NotNull Component muted(@NotNull String key, @NotNull ComponentLike... args) {
        return Translations.component(key, args).color(MUTED);
    }

    private static @NotNull Component lines(@NotNull List<Component> lines, @NotNull Locale locale) {
        return render(Component.join(JoinConfiguration.newlines(), lines), locale);
    }

    private static @NotNull Component render(@NotNull Component component, @NotNull Locale locale) {
        return Translations.render(component, locale);
    }
}
