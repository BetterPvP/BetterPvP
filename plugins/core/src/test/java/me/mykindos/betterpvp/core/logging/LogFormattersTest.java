package me.mykindos.betterpvp.core.logging;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.logging.formatters.ILogFormatter;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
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
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Every log formatter turns a logged action into a chat line and a menu entry. With a full context, each one renders
 * in English with every translation key resolved, names the player it is about, and builds its menu entry.
 */
class LogFormattersTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final String PLAYER = "Steve";

    private static ServerMock server;
    private static MockedStatic<JavaPlugin> plugins;

    @BeforeAll
    static void setUp() {
        MockBukkitGaps.fillDefaultAttributeModifiers();
        server = MockBukkit.mock();
        server.addSimpleWorld("world");
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(LogFormattersTest.class.getClassLoader(), "translations.core");
    }

    @AfterAll
    static void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    static Stream<ILogFormatter> formatters() {
        return LoggerFactory.FORMATTERS.stream().map(type -> {
            try {
                return type.getConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("formatters")
    @DisplayName("The chat line is in English, with no key left unresolved, and names who or what it is about")
    void theChatLineRenders(ILogFormatter formatter) {
        final String line = english(formatter.formatLog(context()));

        assertFalse(line.contains("core.log."), line);
        assertTrue(Stream.of(PLAYER, "Wolves", "Blade").anyMatch(line::contains), line);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("formatters")
    @DisplayName("The menu entry has an icon whose name and lore are in English, with no key left unresolved")
    void theMenuEntryRenders(ILogFormatter formatter) {
        final CachedLog log = new CachedLog("message", formatter.getAction(), System.currentTimeMillis() - 60_000, context());

        final Description description = formatter.getDescription(log, mock(LogRepository.class), mock(Windowed.class));

        final ItemStack icon = description.getIcon().get();
        final List<Component> text = new ArrayList<>();
        text.add(icon.getItemMeta().displayName());
        text.addAll(Objects.requireNonNullElse(icon.getItemMeta().lore(), List.of()));
        for (Component component : text) {
            if (component != null) {
                assertFalse(english(component).contains("core.log."), english(component));
            }
        }
        assertNotNull(description.toSimpleItem());
    }

    @Test
    @DisplayName("Each action has exactly one formatter")
    void actionsAreUnique() {
        final List<String> actions = formatters().map(ILogFormatter::getAction).toList();

        assertEquals(actions.size(), Set.copyOf(actions).size(),
                actions.stream().filter(action -> actions.indexOf(action) != actions.lastIndexOf(action))
                        .collect(Collectors.toSet()).toString());
    }

    @Test
    @DisplayName("The factory formats a log with the formatter for its action, and an unknown action has no line")
    void theFactoryPicksByAction() {
        final LoggerFactory factory = LoggerFactory.getInstance();
        final ILogFormatter drop = formatters().filter(formatter -> formatter.getAction().equals("ITEM_DROP"))
                .findFirst().orElseThrow();
        final CachedLog known = new CachedLog("", "ITEM_DROP", System.currentTimeMillis(), context());
        final CachedLog unknown = new CachedLog("", "NO_SUCH_ACTION", System.currentTimeMillis(), context());

        assertEquals(english(drop.formatLog(context())), english(factory.formatLog(known)));
        assertNull(factory.formatLog(unknown));
        assertNull(factory.formatLog(new CachedLog("", null, 0, context())));
        assertThrows(NoSuchElementException.class,
                () -> factory.getDescription(unknown, mock(LogRepository.class), mock(Windowed.class)));
        assertNull(factory.getDescription(new CachedLog("", "ITEM_DROP", 0, null),
                mock(LogRepository.class), mock(Windowed.class)));
    }

    @Test
    @DisplayName("A formatter without its own entry lists every context value under the action's name")
    void theDefaultEntryListsTheContext() {
        // A mock rather than a class, so LoggerFactoryTest's scan for formatters doesn't find it
        final ILogFormatter plain = mock(ILogFormatter.class, Mockito.CALLS_REAL_METHODS);
        final HashMap<String, String> context = new HashMap<>();
        context.put(LogContext.CLIENT_NAME, PLAYER);

        final ItemStack icon = plain.getDescription(new CachedLog("", "PLAIN", System.currentTimeMillis(), context),
                mock(LogRepository.class), mock(Windowed.class)).getIcon().get();

        assertEquals("PLAIN", PLAIN.serialize(icon.getItemMeta().displayName()));
        assertEquals(2, icon.getItemMeta().lore().size());
        assertTrue(PLAIN.serialize(icon.getItemMeta().lore().get(1)).contains(PLAYER));
        assertSame(LogContext.TARGET_CLAN_NAME, LogContext.getAltContext(LogContext.CLAN_NAME));
    }

    private static HashMap<String, String> context() {
        final HashMap<String, String> context = new HashMap<>();
        context.put(LogContext.CLIENT, UUID.randomUUID().toString());
        context.put(LogContext.CLIENT_NAME, PLAYER);
        context.put(LogContext.TARGET_CLIENT, UUID.randomUUID().toString());
        context.put(LogContext.TARGET_CLIENT_NAME, "Alex");
        context.put(LogContext.LOCATION, "world, 10.0, 64.0, -5.0");
        context.put(LogContext.CURRENT_LOCATION, "world, 1.0, 64.0, 1.0");
        context.put(LogContext.NEW_LOCATION, "world, 2.0, 64.0, 2.0");
        context.put(LogContext.CHUNK, "world/ 1/ 2");
        context.put(LogContext.BLOCK, "CHEST");
        context.put(LogContext.CLAN, UUID.randomUUID().toString());
        context.put(LogContext.CLAN_NAME, "Wolves");
        context.put(LogContext.TARGET_CLAN, UUID.randomUUID().toString());
        context.put(LogContext.TARGET_CLAN_NAME, "Bears");
        context.put(LogContext.CURRENT_CLAN_RANK, "RECRUIT");
        context.put(LogContext.NEW_CLAN_RANK, "MEMBER");
        context.put(LogContext.ITEM, UUID.randomUUID().toString());
        context.put(LogContext.ITEM_NAME, "Blade");
        context.put(LogContext.SOURCE, "Dungeon");
        context.put(LogContext.CURRENCY, "250");
        // Player deaths log who died and who killed them under their own keys
        context.put("Victim", PLAYER);
        context.put("Killer", "Alex");
        return context;
    }

    private static String english(Component component) {
        return PLAIN.serialize(Translations.render(component, (Locale) null));
    }
}
