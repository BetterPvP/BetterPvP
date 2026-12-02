package me.mykindos.betterpvp.clans.world.resource;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import dev.brauw.mapper.Mapper;
import dev.brauw.mapper.region.CuboidRegion;
import dev.brauw.mapper.region.PerspectiveRegion;
import dev.brauw.mapper.region.PointRegion;
import dev.brauw.mapper.region.Region;
import dev.brauw.mapper.tag.PatternTag;
import dev.brauw.mapper.tag.SimpleTag;
import dev.brauw.mapper.tag.Tag;
import dev.brauw.mapper.tag.TagRegistry;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.zone.ClanZones;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.utilities.MapperHelper;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSelector;
import me.mykindos.betterpvp.core.world.mapper.RegionIndex;
import me.mykindos.betterpvp.core.world.mapper.RegionTags;
import me.mykindos.betterpvp.core.world.zone.RegionBounds;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneGameMode;
import me.mykindos.betterpvp.core.world.zone.ZoneRuleContainer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.apache.commons.lang3.tuple.Pair;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.TextDisplay;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Loads resource nodes from {@code scenes/props/*.yml} (one file per node type) into individual {@link World}s. For
 * each definition it matches Mapper regions in a world — by tag (every region carrying the tag) or by name — and per
 * match builds the gate {@link Zone}, spawns the {@link ResourceNodeProp} label, and registers the node with
 * {@link ResourceNodeManager}. A world that appears after startup (e.g. a discovery island cloned from a template at
 * runtime) gets its nodes without disturbing any other world.
 * <p>
 * A file may declare a {@code parent} to inherit from another definition as a template, setting only the keys it wants
 * to override. The parent is referenced either by id ({@code parent: copper_mine} or {@code parent: {id: copper_mine}})
 * or by file ({@code parent: {file: templates/ore_base.yml}}, relative to {@code scenes/props}). Inheritance is a deep
 * merge — nested blocks such as {@code ore:} merge key-by-key, while scalars and lists are replaced wholesale — and
 * chains to any depth. Template-only files (no {@code match} selector) live in a subfolder so they resolve as parents
 * but are never spawned themselves.
 * <p>
 * <h3>Per-world tracking</h3>
 * Definitions ({@code scenes/props/*.yml}, parsed and template-merged) are world-agnostic and parsed once, then reused
 * to scan every world. Spawned state is owned by each world's content scope, so a world going away tears down only
 * its own nodes. Zone keys are namespaced with the sanitised world name so cloned worlds, which carry identical Mapper
 * region ids, never collide in the zone manager.
 */
@CustomLog
@Singleton
@PluginAdapter("Mapper")
public class ResourceNodeContent implements WorldContent {

    private final Clans clans;
    private final ClientManager clientManager;
    private final ResourceNodeFactory factory;
    private final ResourceArchetypeRegistry archetypeRegistry;
    private final ResourceNodeManager manager;
    private final ResourceNodeLabelService labelService;
    private final WorldContentService contentService;

    private static final String PARENT_KEY = "parent";

    private @Nullable List<Pair<ResourceNodeDefinition, ResourceArchetype>> definitions;
    private boolean tagsRegistered;

    @Inject
    ResourceNodeContent(Clans clans, ClientManager clientManager, ResourceNodeFactory factory,
                        ResourceArchetypeRegistry archetypeRegistry, ResourceNodeManager manager,
                        ResourceNodeLabelService labelService, WorldContentService contentService) {
        this.clans = clans;
        this.clientManager = clientManager;
        this.factory = factory;
        this.archetypeRegistry = archetypeRegistry;
        this.manager = manager;
        this.labelService = labelService;
        this.contentService = contentService;
    }

    /**
     * Adds resource nodes to every world's content. The node files are dropped on a module reload so edited ones are
     * read again, and every world load in between reuses them.
     */
    void register() {
        contentService.register(clans, new WorldContentBinding(WorldSelector.any(), () -> List.of(this))
                .withOnReload(() -> definitions = null));
    }

    /** Scans {@code world} for matching regions and spawns a node per match. */
    @Override
    public void install(@NotNull World world, @NotNull RegionIndex regions, @NotNull WorldContentScope scope) {
        ensureDefinitionsParsed();
        if (definitions == null || definitions.isEmpty()) {
            return;
        }

        int nodes = 0;
        for (Pair<ResourceNodeDefinition, ResourceArchetype> node : definitions) {
            final ResourceNodeDefinition definition = node.getLeft();
            final ResourceArchetype archetype = node.getRight();
            for (Region region : match(definition, regions.all(), archetype.regionType())) {
                region.setWorld(world);
                spawnNode(definition, archetype, region, world, regions.all(), scope);
                nodes++;
            }
        }
        if (nodes > 0) {
            log.info("Loaded {} resource node(s) for world '{}'", nodes, world.getName()).submit();
        }
    }

    /**
     * Parses every {@code scenes/props/*.yml} definition, caching the result so per-world loads reuse it.
     */
    private void ensureDefinitionsParsed() {
        if (definitions != null) {
            return;
        }

        final File folder = new File(clans.getDataFolder(), "scenes/props");
        final File[] files = folder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null || files.length == 0) {
            log.warn("No resource node files found in {}", folder).submit();
            definitions = List.of();
            return;
        }

        // Index every yml (recursively, so template-only files in subfolders count) by id for `parent` resolution.
        // Spawning still only considers top-level files, so a pure template is never loaded as a (broken) node.
        final Map<String, File> templatesById = new HashMap<>();
        indexById(folder, templatesById);

        final List<Pair<ResourceNodeDefinition, ResourceArchetype>> parsed = new ArrayList<>();
        for (File file : files) {
            final String id = file.getName().substring(0, file.getName().lastIndexOf('.'));
            final ConfigurationSection config = resolveConfig(file, folder, templatesById, new LinkedHashSet<>());
            if (config == null) {
                continue; // unresolved/cyclic parent - already logged
            }
            final ResourceNodeDefinition definition = ResourceNodeDefinition.from(id, config);
            if (definition == null) {
                log.warn("Resource node file '{}' is missing 'archetype' or a 'match' selector - skipping", file.getName()).submit();
                continue;
            }
            final Optional<ResourceArchetype> archetype = archetypeRegistry.get(definition.getArchetype());
            if (archetype.isEmpty()) {
                log.warn("Resource node '{}' uses unknown archetype '{}' - skipping", id, definition.getArchetype()).submit();
                continue;
            }
            parsed.add(Pair.of(definition, archetype.get()));
        }
        definitions = parsed;
        log.info("Parsed {} resource node definition(s) from {} file(s)", parsed.size(), files.length).submit();

        if (!parsed.isEmpty() && !tagsRegistered) {
            registerTags(parsed);
            tagsRegistered = true;
        }
    }

    /**
     * Registers this framework's region tags with Mapper so they are offered in the in-world tag GUI/commands when a
     * builder edits a resource region. Mapper offers a tag on a region keyed by the region's <em>name</em>
     * ({@link Tag#supportsRegion}), so we collect every node's binding identifier — its {@code match.name}, or its
     * {@code match.tag} which by convention doubles as the region name — and offer the shared modifier tags
     * ({@code level:NN}, {@code name:...}, {@code label}) across all of them at once. Each tag-bound node additionally
     * contributes its own marker {@link SimpleTag} so the binding tag itself is suggestable.
     * <p>
     * Mapper's {@link TagRegistry} is process-global and append-only (it has no unregister), so this runs once per
     * server lifetime even though {@link #ensureDefinitionsParsed()} could otherwise re-run on module reload — tags for
     * regions added to a map after startup become available on a full restart.
     */
    private void registerTags(@NotNull List<Pair<ResourceNodeDefinition, ResourceArchetype>> definitions) {
        final Set<String> regionNames = new LinkedHashSet<>();
        final Map<String, Region.RegionType> expectedTypes = new HashMap<>();
        for (Pair<ResourceNodeDefinition, ResourceArchetype> entry : definitions) {
            final ResourceNodeDefinition definition = entry.getLeft();
            final String regionName = definition.getMatchName();
            if (regionName == null || regionName.isBlank()) {
                continue;
            }
            regionNames.add(regionName);
            expectedTypes.put(regionName.toLowerCase(Locale.ROOT), entry.getRight().regionType());
        }
        if (regionNames.isEmpty()) {
            return;
        }

        final TagRegistry tagRegistry = Mapper.get().getTagRegistry();
        tagRegistry.register(
                new PatternTag("level", "level:\\d+", "level:<number>",
                        "Overrides the required profession level for this placement", true, regionNames),
                new PatternTag("name", "name:.+", "name:<text>",
                        "Overrides the display name for this placement", true, regionNames));
        log.info("Registered resource node tags on {} region name(s)", regionNames.size()).submit();

        registerValidator(expectedTypes);
    }

    /**
     * Registers the save-time check for these node regions.
     * <p>
     * Guarded separately from tag registration, and on {@link Throwable} rather than
     * {@link Exception}: an older Mapper without the validation API surfaces as
     * {@link NoClassDefFoundError}, and a missing editor convenience must never stop nodes loading.
     */
    private void registerValidator(@NotNull Map<String, Region.RegionType> expectedTypes) {
        try {
            Mapper.get().getValidationRegistry().register(new ResourceNodeValidator(expectedTypes));
        } catch (Throwable throwable) {
            log.warn("Could not register the resource node validator - check the Mapper plugin version",
                    throwable).submit();
        }
    }

    /** Recursively maps {@code <id> -> file} for every {@code .yml} under {@code folder}, so templates can be referenced by id. */
    private void indexById(@NotNull File folder, @NotNull Map<String, File> out) {
        final File[] entries = folder.listFiles();
        if (entries == null) {
            return;
        }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                indexById(entry, out);
            } else if (entry.getName().toLowerCase(Locale.ROOT).endsWith(".yml")) {
                final String id = entry.getName().substring(0, entry.getName().lastIndexOf('.'));
                final File clash = out.putIfAbsent(id, entry);
                if (clash != null) {
                    log.warn("Duplicate resource node id '{}' ({} and {}) - keeping the first for parent resolution",
                            id, clash.getName(), entry.getName()).submit();
                }
            }
        }
    }

    /**
     * Loads {@code file} and, if it declares a {@code parent}, overlays it onto the resolved parent so a file can inherit
     * a template and override only the keys it sets. Returns the file's own config verbatim when it has no parent, or
     * {@code null} if a declared parent is missing or the inheritance chain is cyclic (both logged).
     *
     * @param visiting the chain currently being resolved (canonical files), used to detect cycles
     */
    private @Nullable ConfigurationSection resolveConfig(@NotNull File file, @NotNull File propsFolder,
                                                         @NotNull Map<String, File> templatesById,
                                                         @NotNull Set<File> visiting) {
        final File canonical = file.getAbsoluteFile();
        if (!visiting.add(canonical)) {
            log.warn("Resource node template cycle detected at '{}' - skipping", file.getName()).submit();
            return null;
        }

        final ExtendedYamlConfiguration config = ExtendedYamlConfiguration.loadConfiguration(file);
        final File parentFile = parentFile(file, config, propsFolder, templatesById);
        if (parentFile == null) {
            return config.isSet(PARENT_KEY) ? null : config; // declared-but-unresolved already logged in parentFile()
        }

        final ConfigurationSection parent = resolveConfig(parentFile, propsFolder, templatesById, visiting);
        if (parent == null) {
            return null; // broken parent chain - don't spawn a half-configured node
        }

        final YamlConfiguration merged = new YamlConfiguration();
        deepMerge(merged, parent);  // template first...
        deepMerge(merged, config);  // ...then this file's overrides win
        merged.set(PARENT_KEY, null); // strip the control key so it never reaches archetype parsing
        return merged;
    }

    /** Resolves a file's {@code parent} declaration (scalar id, {@code parent.id}, or {@code parent.file}) to a file. */
    private @Nullable File parentFile(@NotNull File file, @NotNull ConfigurationSection config,
                                      @NotNull File propsFolder, @NotNull Map<String, File> templatesById) {
        String byId = null;
        String byFile = null;
        if (config.isConfigurationSection(PARENT_KEY)) {
            final ConfigurationSection parent = config.getConfigurationSection(PARENT_KEY);
            byId = parent.getString("id");
            byFile = parent.getString("file");
        } else if (config.isString(PARENT_KEY)) {
            byId = config.getString(PARENT_KEY); // shorthand: a bare string is an id
        } else if (!config.isSet(PARENT_KEY)) {
            return null;
        }

        if (byFile != null && !byFile.isBlank()) {
            final String relative = byFile.toLowerCase(Locale.ROOT).endsWith(".yml") ? byFile : byFile + ".yml";
            final File resolved = new File(propsFolder, relative);
            if (!resolved.isFile()) {
                log.warn("Resource node '{}' references missing parent file '{}' - skipping", file.getName(), byFile).submit();
                return null;
            }
            return resolved;
        }
        if (byId != null && !byId.isBlank()) {
            final File resolved = templatesById.get(byId);
            if (resolved == null) {
                log.warn("Resource node '{}' references unknown parent id '{}' - skipping", file.getName(), byId).submit();
            }
            return resolved;
        }
        log.warn("Resource node '{}' has an empty 'parent' declaration - skipping", file.getName()).submit();
        return null;
    }

    /** Deep-merges {@code overlay} into {@code base}: nested sections recurse; scalars and lists are replaced wholesale. */
    private static void deepMerge(@NotNull ConfigurationSection base, @NotNull ConfigurationSection overlay) {
        for (String key : overlay.getKeys(false)) {
            if (overlay.isConfigurationSection(key)) {
                final ConfigurationSection target = base.isConfigurationSection(key)
                        ? base.getConfigurationSection(key) : base.createSection(key);
                deepMerge(target, overlay.getConfigurationSection(key));
            } else {
                base.set(key, overlay.get(key));
            }
        }
    }

    private List<Region> match(@NotNull ResourceNodeDefinition definition, @NotNull Collection<Region> regions,
                               @NotNull Region.RegionType type) {
        final Class<? extends Region> regionClass =
                type == Region.RegionType.PERSPECTIVE ? PerspectiveRegion.class : CuboidRegion.class;
        if (definition.getMatchName() != null) {
            return new ArrayList<>(MapperHelper.findRegions(regions, definition.getMatchName(), regionClass));
        }
        return List.of();
    }

    private void spawnNode(@NotNull ResourceNodeDefinition definition, @NotNull ResourceArchetype archetype,
                           @NotNull Region region, @NotNull World world, @NotNull Collection<Region> regions,
                           @NotNull WorldContentScope scope) {
        final CuboidRegion bounds = archetype.zoneBounds(definition, region);
        bounds.setWorld(world);
        final RegionTags tags = new RegionTags(region.getOptions().getTags());
        final int level = tags.getInt("level", definition.getLevel());
        final String displayName = tags.getString("name", definition.getDisplayName());

        final ZoneRuleContainer rules = new ZoneRuleContainer();
        rules.add(new ResourceNodeRule(clientManager));

        final Zone.ZoneBuilder builder = Zone.builder()
                .key(nodeKey(region, world))
                .displayName(Component.text(displayName))
                .bounds(RegionBounds.of(bounds))
                .priority(ClanZones.SERVER_REGION_PRIORITY + 5)
                // A node is somewhere you harvest, so it puts players in survival wherever it is placed - a mine in the
                // spawn world is mineable for the same reason one in the wilderness is. What may actually be taken out
                // of it is still ResourceNodeRule's decision, not the game mode's.
                .gameMode(ZoneGameMode.of(GameMode.SURVIVAL))
                .tag("resource_node");
        archetype.zoneTags().forEach(builder::tag);
        final Zone zone = builder.rules(rules).build();
        final Component label = Component.text(displayName, NamedTextColor.GREEN)
                .appendNewline()
                .append(Component.text("Level " + level, NamedTextColor.GRAY));

        final List<Location> labelLocations = resolveLabelLocations(bounds, regions, world);
        final ResourceNodeProp prop = new ResourceNodeProp(factory, definition, archetype, region, level, zone, label, labelLocations, labelService);

        // A node whose content is unusable (a tree with no loadable schematic, say) must not take the rest of the world
        // down with it, so its zone is only registered once everything else has succeeded.
        try {
            // Capture the archetype's world state once at load (ore snapshot / tree placement) - it works off the region
            // and definition, not the label entity, so it runs before the prop materializes and persists across chunk
            // cycles.
            archetype.onActivate(prop);

            // Chunk-managed: the label entities and respawn tick (re)materialize with the node's chunk; the first label is
            // re-spawned by this factory on every materialization. Harvest routing (manager) is keyed by the stable zone, so
            // it is registered once here and works regardless of the labels' materialization state.
            manager.register(prop);
            scope.onRelease(() -> manager.unregister(prop));
            scope.add(new SceneSpawn(prop, labelLocations.getFirst(), loc -> loc.getWorld().spawn(loc, TextDisplay.class)));
            scope.add(zone);
        } catch (Exception exception) {
            log.warn("Skipping resource node '{}' in world '{}'", definition.getId(), world.getName(), exception).submit();
        }
    }

    /**
     * Resolves where a node's labels go: every Mapper point/perspective marker tagged {@code label} that lies inside
     * the node's region (full 3D containment, the same test zone membership uses, so nodes can share x/z columns).
     * Falls back to a single auto-computed label above the region centre when no markers are present.
     */
    private @NotNull List<Location> resolveLabelLocations(@NotNull CuboidRegion region,
                                                          @NotNull Collection<Region> regions, @NotNull World world) {
        final List<Location> markers = new ArrayList<>();
        for (Region other : regions) {
            if (!(other instanceof PointRegion point)) {
                continue;
            }
            if (!other.getName().equals("label")) {
                continue;
            }
            final Location location = point.getLocation();
            if (location == null) {
                continue;
            }
            // Re-home onto the node's world so the region's world-aware containment check matches.
            final Location worldLocation = new Location(world, location.getX(), location.getY(), location.getZ());
            if (region.contains(worldLocation)) {
                markers.add(worldLocation);
            }
        }
        return markers.isEmpty() ? List.of(labelLocation(region)) : markers;
    }

    private static @NotNull Location labelLocation(@NotNull CuboidRegion region) {
        final Location min = region.getMin();
        final Location max = region.getMax();
        final double x = (min.getX() + max.getX()) / 2.0 + 0.5;
        final double z = (min.getZ() + max.getZ()) / 2.0 + 0.5;
        final double y = max.getY() + 2.0;
        return new Location(min.getWorld(), x, y, z);
    }

    /**
     * Namespaces the zone key with the sanitised world name, alongside the region id, so worlds cloned from the same
     * template (which carry identical Mapper region ids) register distinct {@link Zone}s instead of silently
     * overwriting one another in {@link ZoneManager}.
     */
    static @NotNull Key nodeKey(@NotNull Region region, @NotNull World world) {
        final String value = "resource_" + sanitizeForKey(world.getName()) + "_" + region.getId().toString().toLowerCase(Locale.ROOT);
        return Key.key("clans", value); // throws if somehow still not a legal Key value - a hard fail beats a silent collision
    }

    /** Lowercases and replaces every character outside {@code [a-z0-9_.-]} with {@code _}, matching Adventure's Key value charset. */
    static @NotNull String sanitizeForKey(@NotNull String raw) {
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.\\-]", "_");
    }
}
