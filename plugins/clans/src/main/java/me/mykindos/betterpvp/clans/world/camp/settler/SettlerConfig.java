package me.mykindos.betterpvp.clans.world.camp.settler;

import com.google.common.hash.Hashing;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import lombok.Value;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.SettlerTable;
import me.mykindos.betterpvp.core.world.settler.SettlerTool;
import me.mykindos.betterpvp.core.world.settler.crew.CrewNumbers;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The numbers settlers run on, read from {@code settlers.yml}. */
@Singleton
@CustomLog
public class SettlerConfig implements Reloadable {

    private final Clans clans;

    /** What new settlers are rolled from. */
    @Getter
    private SettlerTable table;
    /** How many settlers a camp with a Great Hall can have. */
    @Getter
    private int population;
    /** How many of them can be Workers. */
    @Getter
    private int workers;
    /** How many more can be Workers with a Workshop. */
    @Getter
    private int workshopWorkers;
    private final Map<String, Map<String, Object>> looks = new HashMap<>();
    private final Map<String, List<SettlerTool>> tools = new HashMap<>();
    private final Map<String, String> portraits = new HashMap<>();
    private final Map<SettlerRarity, Integer> prosperityValues = new EnumMap<>(SettlerRarity.class);
    @Getter
    private CrewNumbers crewNumbers = CrewNumbers.PLAIN;
    /** What every new camp starts with. */
    @Getter
    private List<Starter> startingSettlers = List.of();

    @Inject
    SettlerConfig(@NotNull Clans clans) {
        this.clans = clans;
        reload();
    }

    @Override
    public void reload() {
        final ExtendedYamlConfiguration config = clans.getConfig("settlers");

        final Map<String, List<String>> histories = new LinkedHashMap<>();
        final ConfigurationSection historySection = config.getConfigurationSection("histories");
        if (historySection != null) {
            historySection.getKeys(false).forEach(source ->
                    histories.put(source, List.copyOf(historySection.getStringList(source))));
        }

        table = new SettlerTable(List.copyOf(config.getStringList("names.first")),
                List.copyOf(config.getStringList("names.bynames")), histories);
        population = config.getInt("population.settlers", 6);
        workers = config.getInt("population.workers", 2);
        workshopWorkers = config.getInt("population.workshop-workers", 1);

        looks.clear();
        tools.clear();
        final ConfigurationSection lookSection = config.getConfigurationSection("looks");
        if (lookSection != null) {
            for (String kind : lookSection.getKeys(false)) {
                final ConfigurationSection look = lookSection.getConfigurationSection(kind);
                if (look == null) {
                    continue;
                }
                addLook(kind, look);
                final ConfigurationSection rarityLooks = look.getConfigurationSection("rarities");
                if (rarityLooks != null) {
                    for (String rarity : rarityLooks.getKeys(false)) {
                        final ConfigurationSection byRarity = rarityLooks.getConfigurationSection(rarity);
                        if (byRarity != null) {
                            addLook(kind + "." + rarity.toLowerCase(Locale.ROOT), byRarity);
                        }
                    }
                }
            }
        }

        portraits.clear();
        final ConfigurationSection portraitSection = config.getConfigurationSection("portraits");
        if (portraitSection != null) {
            portraitSection.getKeys(false).forEach(skin -> portraits.put(skin, portraitSection.getString(skin)));
        }

        final Map<SettlerRarity, Double> strengths = new EnumMap<>(SettlerRarity.class);
        for (SettlerRarity rarity : SettlerRarity.values()) {
            strengths.put(rarity, config.getDouble("crews.strength." + rarity.name().toLowerCase(Locale.ROOT), 1));
        }
        crewNumbers = new CrewNumbers(config.getInt("crews.max-size", 5), config.getDouble("crews.max-speed", 4),
                config.getDouble("crews.extra-speed", 0.5), strengths);

        prosperityValues.clear();
        for (SettlerRarity rarity : SettlerRarity.values()) {
            prosperityValues.put(rarity, config.getInt("prosperity.values." + rarity.name().toLowerCase(Locale.ROOT),
                    10 << rarity.ordinal()));
        }

        final List<Starter> starters = new ArrayList<>();
        for (Map<?, ?> starter : config.getMapList("starting-settlers")) {
            try {
                starters.add(new Starter(
                        SettlerKind.valueOf(String.valueOf(starter.get("kind")).toUpperCase(Locale.ROOT)),
                        SettlerRarity.valueOf(String.valueOf(starter.get("rarity")).toUpperCase(Locale.ROOT))));
            } catch (IllegalArgumentException exception) {
                log.warn("Unknown kind or rarity in settlers.yml starting-settlers: {}", starter).submit();
            }
        }
        startingSettlers = List.copyOf(starters);
    }

    private void addLook(@NotNull String id, @NotNull ConfigurationSection look) {
        looks.put(id, values(look));
        if (look.isList("tools")) {
            tools.put(id, tools(look.getMapList("tools")));
        }
    }

    private static @NotNull Map<String, Object> values(@NotNull ConfigurationSection section) {
        final Map<String, Object> values = new HashMap<>();
        for (String key : section.getKeys(false)) {
            if (!section.isConfigurationSection(key)) {
                values.put(key, section.get(key));
            }
        }
        return values;
    }

    /** The default look. */
    public @NotNull SettlerLook defaultLook() {
        return look(List.of("default"), "");
    }

    /** The look of {@code settler}: the default, overridden by its kind's, overridden by that kind's for its rarity. */
    public @NotNull SettlerLook look(@NotNull Settler settler) {
        final String kind = settler.getKind().name().toLowerCase(Locale.ROOT);
        return look(List.of("default", kind, kind + "." + settler.getRarity().name().toLowerCase(Locale.ROOT)),
                settler.getId().toString());
    }

    /**
     * A look named in settlers.yml, such as the Steward's, over the default.
     *
     * @param wearer who wears it. The same one always gets the same skin
     */
    public @NotNull SettlerLook look(@NotNull String id, @NotNull String wearer) {
        return look(List.of("default", id), wearer);
    }

    private @NotNull SettlerLook look(@NotNull List<String> layers, @NotNull String wearer) {
        final Map<String, Object> merged = new HashMap<>();
        layers.forEach(layer -> merged.putAll(looks.getOrDefault(layer, Map.of())));
        final Object size = merged.get("size");
        final Object skin = merged.get("skin");
        return new SettlerLook(String.valueOf(merged.getOrDefault("model", "scene_market_1")),
                skin instanceof List<?> skins ? pick(skins, wearer) : (String) skin,
                String.valueOf(merged.getOrDefault("idle", "idle")),
                String.valueOf(merged.getOrDefault("walk", "walk")),
                String.valueOf(merged.getOrDefault("work", "idle")),
                size instanceof Number number ? number.doubleValue() : 1.0,
                layers.reversed().stream().filter(tools::containsKey).findFirst().map(tools::get).orElseGet(List::of));
    }

    private static @NotNull List<SettlerTool> tools(@NotNull List<Map<?, ?>> configured) {
        final List<SettlerTool> tools = new ArrayList<>();
        for (Map<?, ?> tool : configured) {
            if (tool.get("item") instanceof String item && NamespacedKey.fromString(item) instanceof NamespacedKey key
                    && tool.get("work") instanceof String work) {
                tools.add(new SettlerTool(key, work));
            } else {
                log.warn("A tool in settlers.yml looks needs an item and a work clip: {}", tool).submit();
            }
        }
        return List.copyOf(tools);
    }

    /** Each skin draws a number for the wearer and the highest wins, so a new skin only takes over those it wins. */
    private static @Nullable String pick(@NotNull List<?> skins, @NotNull String wearer) {
        return skins.stream()
                .map(String::valueOf)
                .max(Comparator.comparingLong(skin ->
                        Hashing.murmur3_128().hashString(wearer + skin, StandardCharsets.UTF_8).asLong()))
                .orElse(null);
    }

    /** The name of the portrait of skin {@code skin}, its own name unless settlers.yml has another. */
    public @NotNull String portrait(@NotNull String skin) {
        return portraits.getOrDefault(skin, skin);
    }

    /** What one settler of {@code rarity} adds to its camp's Prosperity. */
    public int prosperityValue(@NotNull SettlerRarity rarity) {
        return prosperityValues.getOrDefault(rarity, 0);
    }

    /** One settler every new camp starts with. */
    @Value
    public static class Starter {
        SettlerKind kind;
        SettlerRarity rarity;
    }
}
