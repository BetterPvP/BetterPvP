package me.mykindos.betterpvp.core.menu.button;

import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.filter.FilterButton;
import me.mykindos.betterpvp.core.menu.button.filter.NameSearchButton;
import me.mykindos.betterpvp.core.menu.button.filter.RaritySearchButton;
import me.mykindos.betterpvp.core.menu.button.filter.StringContext;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.net.URI;
import java.net.MalformedURLException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static me.mykindos.betterpvp.core.menu.MenuText.lore;
import static me.mykindos.betterpvp.core.menu.MenuText.name;
import static me.mykindos.betterpvp.core.menu.MenuText.plain;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shared buttons, each placed in a one-row menu and clicked as a player would. */
class MenuButtonsTest {

    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aFilterCyclesForwardOnLeftClickAndBackOnRightClickWrappingAtTheEnds() {
        final FilterButton<AbstractGui, StringContext> filter = new FilterButton<>("Type",
                List.of(new StringContext("Axe"), new StringContext("Bow"), new StringContext("Sword")), 2, Material.HOPPER);
        filter.add(new StringContext("Axe"));
        show(filter);
        assertEquals("Axe", filter.getSelectedFilter().getDisplay(), "starts on the first one given");
        assertEquals(List.of("Axe «", "Bow"), lore(MenuWindows.shown(player).getItem(0)));

        MenuWindows.click(player, 0, ClickType.LEFT);
        MenuWindows.click(player, 0, ClickType.LEFT);
        assertEquals("Sword", filter.getSelectedFilter().getDisplay());
        assertEquals(List.of("Bow", "Sword «"), lore(MenuWindows.shown(player).getItem(0)));

        MenuWindows.click(player, 0, ClickType.LEFT);
        assertEquals("Axe", filter.getSelectedFilter().getDisplay(), "wraps to the start");
        MenuWindows.click(player, 0, ClickType.RIGHT);
        assertEquals("Sword", filter.getSelectedFilter().getDisplay(), "and back round to the end");
        assertEquals(3, filter.getContexts().size(), "a filter already listed isn't added twice");
    }

    @Test
    void aFilterCanBeSetDirectlyButOnlyToOneItLists() {
        final FilterButton<AbstractGui, StringContext> filter = new FilterButton<>("Type",
                List.of(new StringContext("Axe"), new StringContext("Bow")), 3, Material.HOPPER);
        final AtomicInteger refreshes = new AtomicInteger();
        filter.setRefresh(() -> {
            refreshes.incrementAndGet();
            return CompletableFuture.completedFuture(true);
        });

        filter.setSelectedFilter(new StringContext("Bow"));
        filter.setSelectedFilter(null);

        assertEquals("Bow", filter.getSelectedFilter().getDisplay());
        assertEquals(1, refreshes.get());
        assertThrows(NoSuchElementException.class, () -> filter.setSelectedFilter(new StringContext("Mace")));
    }

    @Test
    void theRarityFilterStepsThroughEveryRarityAfterAll() {
        final AtomicReference<ItemRarity> rarity = new AtomicReference<>();
        final AtomicInteger refreshes = new AtomicInteger();
        final RaritySearchButton button = new RaritySearchButton(rarity::get, rarity::set, refreshes::incrementAndGet);
        show(button);
        assertEquals("core.menu.button.rarity.all", name(MenuWindows.shown(player).getItem(0)));
        assertEquals(ItemRarity.values().length, lore(MenuWindows.shown(player).getItem(0)).size());

        MenuWindows.click(player, 0, ClickType.LEFT);
        assertEquals(ItemRarity.COMMON, rarity.get());
        MenuWindows.click(player, 0, ClickType.RIGHT);
        MenuWindows.click(player, 0, ClickType.RIGHT);

        assertEquals(ItemRarity.MYTHICAL, rarity.get(), "back past all to the rarest");
        assertEquals(3, refreshes.get());
        assertEquals(0.4, button.getCooldown());
    }

    @Test
    void theNameSearchShowsWhatIsSearchedAndRightClickClearsIt() {
        final AtomicReference<String> search = new AtomicReference<>("iron_sword");
        show(new NameSearchButton(Component.text("items"), search::get, search::set));
        assertEquals("core.menu.button.search.with iron_sword", name(MenuWindows.shown(player).getItem(0)));

        MenuWindows.click(player, 0, ClickType.RIGHT);

        assertNull(search.get());
        assertEquals("core.menu.button.search.name", name(MenuWindows.shown(player).getItem(0)));
    }

    @Test
    void aDescriptionListsItsPropertiesAndRunsItsClick() {
        final AtomicInteger clicks = new AtomicInteger();
        final Description description = Description.builder()
                .icon(new ItemStack(Material.DIAMOND_SWORD))
                .property("Damage", Component.text("7"))
                .clickFunction(click -> clicks.incrementAndGet())
                .build();
        show(new DescriptionButton(description), new DescriptionButton(Description.builder()
                .icon(new ItemStack(Material.STONE)).build()));

        assertEquals(List.of("Damage: 7"), lore(MenuWindows.shown(player).getItem(0)));
        MenuWindows.click(player, 0, ClickType.LEFT);
        MenuWindows.click(player, 1, ClickType.LEFT);

        assertEquals(1, clicks.get());
    }

    @Test
    void anInfoTabShowsItsFirstLineAsTheNameAndSendsItsArticlesWhenClicked() throws MalformedURLException {
        final InfoTabButton info = InfoTabButton.builder()
                .descriptionLine(Component.text("Forging"))
                .descriptionLine(Component.text("Heat the metal first."))
                .wikiEntry("Guide", URI.create("https://wiki.example/forging").toURL())
                .build();
        final InfoTabButton plain = InfoTabButton.builder().icon(new ItemStack(Material.AIR))
                .description(Component.text("A short note")).build();
        show(info, plain);

        assertEquals("Forging", name(MenuWindows.shown(player).getItem(0)));
        assertEquals(List.of("Heat the metal first."), lore(MenuWindows.shown(player).getItem(0)));
        assertEquals("A short note", name(MenuWindows.shown(player).getItem(1)));

        MenuWindows.click(player, 1, ClickType.LEFT);
        assertNull(player.nextComponentMessage(), "nothing to send without articles");

        MenuWindows.click(player, 0, ClickType.LEFT);

        boolean linked = false;
        for (Component message = player.nextComponentMessage(); message != null; message = player.nextComponentMessage()) {
            linked |= plain(message).contains("https://wiki.example/forging");
        }
        assertTrue(linked);
        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(player), "the menu closes for the chat");
    }

    @Test
    void theCursorButtonSwapsWhatTwoPlayersHold() {
        final PlayerMock target = server.addPlayer();
        target.setItemOnCursor(new ItemStack(Material.EMERALD));
        show(new CursorButton(target));
        assertEquals(Material.EMERALD, MenuWindows.shown(player).getItem(0).getType());

        player.setItemOnCursor(new ItemStack(Material.DIAMOND));
        MenuWindows.click(player, 0, ClickType.LEFT);

        assertEquals(Material.EMERALD, player.getItemOnCursor().getType());
        assertEquals(Material.DIAMOND, target.getItemOnCursor().getType());
    }

    @Test
    void theBackTabRunsItsActionOrClosesWithNowhereToGo() {
        final AtomicInteger backs = new AtomicInteger();
        show(new BackTabButton(backs::incrementAndGet), new BackTabButton((Windowed) null));
        assertEquals("core.menu.button.back.name", name(MenuWindows.shown(player).getItem(0)));

        MenuWindows.click(player, 0, ClickType.LEFT);
        assertEquals(1, backs.get());

        MenuWindows.click(player, 1, ClickType.LEFT);
        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(player));
    }

    @Test
    void aFlashingBackButtonAlternatesItsCallToClick() throws InterruptedException {
        final AtomicInteger backs = new AtomicInteger();
        final Row previous = new Row();
        final BackButton back = new BackButton(previous, backs::incrementAndGet);
        assertFalse(back.isFlash(), "not flashing unless asked");
        back.setFlashing(true);
        back.setFlashPeriod(0);
        show(back);

        // A flash switches once more than its period has passed, so even a period of zero needs a millisecond
        Thread.sleep(5);
        back.handleFlash();
        assertTrue(back.isFlash());
        assertEquals("core.menu.button.click-me.name core.menu.button.back.name", name(MenuWindows.shown(player).getItem(0)));
        Thread.sleep(5);
        back.handleFlash();
        assertFalse(back.isFlash());

        MenuWindows.click(player, 0, ClickType.LEFT);
        assertEquals(1, backs.get());
    }

    @Test
    void longLoreIsWrappedIntoLinesOfAboutThirtyCharacters() {
        final List<Component> lines = Menu.getFixedLore(
                "Strikes the ground and knocks back every enemy standing within a few blocks of you");

        assertTrue(lines.size() > 1);
        for (Component line : lines) {
            assertTrue(plain(line).length() <= 40);
        }
    }

    private void show(Item... items) {
        final Row row = new Row();
        for (int slot = 0; slot < items.length; slot++) {
            row.setItem(slot, items[slot]);
        }
        row.show(player);
    }

    /** A one-row menu to hold the button under test. */
    private static final class Row extends AbstractGui implements Windowed {

        private Row() {
            super(9, 1);
        }

        @Override
        public @NotNull Component getTitle() {
            return Component.text("Row");
        }
    }
}
