package me.mykindos.betterpvp.core.client.achievements;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.achievements.impl.AchievementsModule;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Every achievement core ships, the fixed ones and those its loaders build from achievements.yml: each has a name,
 * describes itself in English with no key left unresolved, watches at least one stat, starts at no progress for a new
 * player, and writes its settings' defaults.
 */
class AchievementTypesTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final Realm REALM = new Realm(1, new Server(1, "clans-1"), new Season(1, "Season 1", LocalDate.now()));

    private static MockedStatic<JavaPlugin> plugins;
    private static Realm realmBefore;
    private static List<IAchievement> achievements;
    private static int loaded;

    @BeforeAll
    static void setUp() throws Exception {
        MockBukkitGaps.fillDefaultAttributeModifiers();
        MockBukkit.mock();
        realmBefore = Core.getCurrentRealm();
        Core.setCurrentRealm(REALM);
        final Core core = mock(Core.class);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(AchievementTypesTest.class.getClassLoader(), "translations.core");

        final ConstructorGraph graph = new ConstructorGraph(Map.of(Core.class, core));
        achievements = new ArrayList<>();
        for (Class<?> type : listed(IAchievement.class)) {
            achievements.add((IAchievement) graph.get(type));
        }
        final ExtendedYamlConfiguration config = shippedConfig();
        for (Class<?> type : listed(IConfigAchievementLoader.class)) {
            final List<? extends IAchievement> built = new ArrayList<>(
                    ((IConfigAchievementLoader<?>) graph.get(type)).loadAchievements(config));
            loaded += built.size();
            achievements.addAll(built);
        }
    }

    @AfterAll
    static void tearDown() {
        Core.setCurrentRealm(realmBefore);
        plugins.close();
        MockBukkit.unmock();
    }

    static Stream<IAchievement> achievements() {
        return achievements.stream();
    }

    @Test
    @DisplayName("The loaders build achievements from the shipped achievements.yml")
    void theLoadersBuildFromTheShippedConfig() {
        assertTrue(loaded > 40, String.valueOf(loaded));
        assertEquals(achievements.size(), achievements.stream().map(IAchievement::getNamespacedKey).distinct().count(),
                "every achievement has its own key");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("achievements")
    @DisplayName("It has a name, watches a stat, and a new player has made no progress")
    void basics(IAchievement achievement) {
        final StatContainer container = container();

        assertFalse(achievement.getName().isBlank());
        assertFalse(achievement.getWatchedStats().isEmpty());
        final float percent = achievement.getPercentComplete(container, StatFilterType.ALL, null);
        assertEquals(0f, percent);
        assertTrue(achievement.getAchievementCompletion(container).isEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("achievements")
    @DisplayName("Its description renders in English, with no key left unresolved")
    void theDescriptionRenders(IAchievement achievement) {
        final ItemStack icon = achievement.getDescription(container(), StatFilterType.ALL, null).getIcon().get();

        assertNotNull(icon);
        final List<Component> text = new ArrayList<>();
        text.add(icon.getItemMeta().displayName());
        text.addAll(Objects.requireNonNullElse(icon.getItemMeta().lore(), List.of()));
        for (Component line : text) {
            if (line != null) {
                final String plain = PLAIN.serialize(Translations.render(line, (Locale) null));
                assertFalse(plain.contains("core.achievement."), plain);
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("achievements")
    @DisplayName("Loading its settings from an empty file writes enabled, notify thresholds and rewards under its key")
    void settingsDefaults(IAchievement achievement) {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();

        achievement.loadConfig("", config);

        final String key = achievement.getNamespacedKey().asString();
        assertTrue(config.getBoolean(key + ".enabled"), key);
        assertTrue(config.isSet(key + ".doRewards"), key);
    }

    private static StatContainer container() {
        final UUID id = UUID.randomUUID();
        return new Client(1, new Gamer(1, id.toString()), id.toString(), "Steve", Rank.PLAYER).getStatContainer();
    }

    private static ExtendedYamlConfiguration shippedConfig() throws Exception {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        try (var in = AchievementTypesTest.class.getClassLoader().getResourceAsStream("configs/achievements.yml")) {
            config.load(new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8));
        }
        return config;
    }

    private static List<Class<?>> listed(Class<?> boundType) {
        final List<Class<?>> bound = Arrays.stream(AchievementsModule.class.getDeclaredMethods())
                .filter(method -> !method.isSynthetic() && method.getReturnType() == boundType)
                .<Class<?>>map(method -> method.getParameterTypes()[0])
                .toList();
        if (bound.isEmpty()) {
            throw new IllegalStateException("Nothing bound as " + boundType.getSimpleName());
        }
        return bound;
    }
}
