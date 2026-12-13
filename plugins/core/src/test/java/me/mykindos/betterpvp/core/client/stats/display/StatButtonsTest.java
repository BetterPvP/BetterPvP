package me.mykindos.betterpvp.core.client.stats.display;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.client.stats.display.championsgame.CTFStatButton;
import me.mykindos.betterpvp.core.client.stats.display.championsgame.DominationStatButton;
import me.mykindos.betterpvp.core.client.stats.display.clans.DungeonClansStatButton;
import me.mykindos.betterpvp.core.client.stats.display.clans.EventClansStatButton;
import me.mykindos.betterpvp.core.client.stats.display.clans.PersonalClansStatButton;
import me.mykindos.betterpvp.core.client.stats.display.clans.PillageClansStatButton;
import me.mykindos.betterpvp.core.client.stats.display.clans.ProgressionClansStatButton;
import me.mykindos.betterpvp.core.client.stats.display.filter.ClanContext;
import me.mykindos.betterpvp.core.client.stats.display.general.DetailedStatsButton;
import me.mykindos.betterpvp.core.client.stats.display.start.ChampionsStatButton;
import me.mykindos.betterpvp.core.client.stats.display.start.ClansStatButton;
import me.mykindos.betterpvp.core.client.stats.display.start.GenericStatButton;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.MinecraftStat;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.inventory.item.impl.controlitem.ControlItem;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.Statistic;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The buttons of the stats menus: each renders, for a player with stats, an icon whose name and lore are in English
 * with no key left unresolved, showing the totals it summarises.
 */
class StatButtonsTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final Realm REALM = new Realm(1, new Server(1, "clans-1"), new Season(1, "Season 1", LocalDate.now()));

    private static Client client;

    @BeforeAll
    static void setUp() {
        MockBukkitGaps.fillDefaultAttributeModifiers();
        MockBukkit.mock();
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(StatButtonsTest.class.getClassLoader(), "translations.core");
        final UUID id = UUID.randomUUID();
        client = new Client(1, new Gamer(1, id.toString()), id.toString(), "Steve", Rank.PLAYER);
        final var stats = client.getStatContainer().getStats();
        stats.increase(REALM, MinecraftStat.builder().statistic(Statistic.KILL_ENTITY).entityType(EntityType.PLAYER).build(), 10L);
        stats.increase(REALM, MinecraftStat.builder().statistic(Statistic.DEATHS).build(), 4L);
        stats.increase(REALM, ClientStat.TIME_PLAYED, 3_600_000L);
        stats.increase(REALM, ClientStat.PLAYER_KILLS, 7L);
    }

    @AfterAll
    static void tearDown() {
        MockBukkit.unmock();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(classes = {GenericStatButton.class, ChampionsStatButton.class, ClansStatButton.class,
            CTFStatButton.class, DominationStatButton.class, DetailedStatsButton.class,
            DungeonClansStatButton.class, EventClansStatButton.class, PersonalClansStatButton.class,
            PillageClansStatButton.class, ProgressionClansStatButton.class})
    @DisplayName("The button renders a translated icon for a player's stats")
    void aButtonRenders(Class<? extends ControlItem<?>> type) throws ReflectiveOperationException {
        final List<String> text = render(type);

        assertFalse(text.isEmpty());
        for (String line : text) {
            assertFalse(line.contains("core.menu."), line);
        }
    }

    @Test
    @DisplayName("The general button shows kills, deaths, their ratio and time played")
    void theGeneralButtonShowsTheTotals() throws ReflectiveOperationException {
        final List<String> text = render(GenericStatButton.class);

        assertTrue(text.contains("Kills: 10"), text.toString());
        assertTrue(text.contains("Deaths: 4"), text.toString());
        assertTrue(text.contains("K/D: 2.5"), text.toString());
        assertTrue(text.stream().anyMatch(line -> line.startsWith("Time Played: 1 hour")), text.toString());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<String> render(Class<? extends ControlItem<?>> type) throws ReflectiveOperationException {
        final IAbstractClansStatMenu menu = mock(IAbstractClansStatMenu.class);
        when(menu.getClient()).thenReturn(client);
        when(menu.getType()).thenReturn(StatFilterType.ALL);
        when(menu.getPeriod()).thenReturn(null);
        when(menu.getClanContext()).thenReturn(ClanContext.ALL);
        final ControlItem button = type.getConstructor().newInstance();
        button.setGui(menu);

        final ItemStack icon = button.getItemProvider(menu).get();
        assertNotNull(icon);
        final ItemMeta meta = icon.getItemMeta();
        return Stream.concat(Stream.of(meta.displayName()),
                        Objects.requireNonNullElse(meta.lore(), List.<Component>of()).stream())
                .filter(Objects::nonNull)
                .map(component -> PLAIN.serialize(Translations.render(component, (Locale) null)))
                .toList();
    }
}
