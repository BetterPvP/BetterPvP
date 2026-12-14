package me.mykindos.betterpvp.core.trade;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.trade.event.TradeCancelledEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Trading through its menus: finding someone at the broker, asking, accepting, and the trade window each side
 * sees while they haggle.
 */
class TradeMenusTest {

    private static final int FIRST_REQUEST = 1;
    private static final int FIRST_TRADER = 19;
    private static final int WAITING_HEAD = 22;
    private static final int OWN_COIN = 36;
    private static final int THEIR_COIN = 44;
    private static final int STATUS = 40;
    private static final int ACCEPT = 46;
    private static final int NUDGE = 49;
    private static final int DENY = 52;
    private static final int NOTICE = 22;
    private static final int THEIR_FIRST_ITEM = 5;

    private final TradeFixture fixture = new TradeFixture();
    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private TradeManager manager;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        alice = server.addPlayer("Alice");
        bob = server.addPlayer("Bob");
        fixture.gamer(alice, 100);
        fixture.gamer(bob, 50);
        @SuppressWarnings("unchecked") final TypedConfig<TradeConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new TradeConfig(120, 5, 60));
        final TradeCurrencyRegistry currencies = mock(TradeCurrencyRegistry.class);
        when(currencies.all()).thenReturn(List.of(fixture.coins));
        manager = new TradeManager(mock(Core.class), new TradeSettlement(fixture.clientManager), fixture.clientManager, currencies,
                mock(SceneInteractionRegistry.class), config);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void askingSomeoneAtTheBrokerPutsTheAskerOnHoldAndTheAskOnTheOtherSidesList() {
        manager.openBroker(alice);
        manager.openBroker(bob);
        manager.tick();

        final ItemStack bobsHead = MenuWindows.shown(alice).getItem(FIRST_TRADER);
        assertEquals(Material.PLAYER_HEAD, bobsHead.getType());
        assertEquals("Bob", text(bobsHead.getItemMeta().displayName()));

        MenuWindows.click(alice, FIRST_TRADER, ClickType.LEFT);

        assertTrue(manager.hasRequested(alice.getUniqueId(), bob.getUniqueId()));
        assertEquals("Bob", text(MenuWindows.shown(alice).getItem(WAITING_HEAD).getItemMeta().displayName()),
                "Alice waits on Bob's head");
        manager.tick();
        assertEquals("Alice", text(MenuWindows.shown(bob).getItem(FIRST_REQUEST).getItemMeta().displayName()));
        assertNull(MenuWindows.shown(bob).getItem(FIRST_TRADER), "Alice left the list to wait");
    }

    @Test
    void walkingAwayFromTheWaitingScreenWithdrawsTheAsk() {
        manager.openBroker(alice);
        manager.openBroker(bob);
        manager.tick();
        MenuWindows.click(alice, FIRST_TRADER, ClickType.LEFT);

        alice.closeInventory();

        assertFalse(manager.hasRequested(alice.getUniqueId(), bob.getUniqueId()));
    }

    @Test
    void rightClickingAnAskDismissesIt() {
        manager.openBroker(bob);
        manager.request(alice, bob);
        manager.tick();

        MenuWindows.click(bob, FIRST_REQUEST, ClickType.RIGHT);

        assertFalse(manager.hasRequested(alice.getUniqueId(), bob.getUniqueId()));
        manager.tick();
        assertNull(MenuWindows.shown(bob).getItem(FIRST_REQUEST));
    }

    @Test
    void someoneAlreadyTradingIsSentAwayFromTheBroker() {
        final TradeSession session = startTrade();

        manager.openBroker(alice);

        assertSame(session, manager.getSession(alice.getUniqueId()));
        assertEquals(Material.LIME_CONCRETE, MenuWindows.shown(alice).getItem(ACCEPT).getType(), "still in the trade");
    }

    @Test
    void acceptingAnAskOpensTheTradeWindowForBoth() {
        final TradeSession session = startTrade();

        assertSame(session, manager.getSession(bob.getUniqueId()));
        for (PlayerMock trader : List.of(alice, bob)) {
            final Inventory window = MenuWindows.shown(trader);
            assertEquals(Material.LIME_CONCRETE, window.getItem(ACCEPT).getType());
            assertEquals(Material.BELL, window.getItem(NUDGE).getType());
            assertEquals(Material.BARRIER, window.getItem(DENY).getType());
            assertEquals(Material.CLOCK, window.getItem(STATUS).getType());
            assertEquals(Material.GOLD_INGOT, window.getItem(OWN_COIN).getType());
            assertEquals(Material.GOLD_INGOT, window.getItem(THEIR_COIN).getType());
            assertEquals(Material.WHITE_STAINED_GLASS_PANE, window.getItem(THEIR_FIRST_ITEM).getType());
        }
        assertEquals("core.trade.button.status.they-have-not", key(lore(MenuWindows.shown(alice).getItem(STATUS), 2)));
    }

    @Test
    void whatOneSideStagesShowsUpInTheOtherSidesWindow() {
        final TradeSession session = startTrade();

        session.offerOf(alice.getUniqueId()).getItems().setItem(null, 0, new ItemStack(Material.DIAMOND, 3));
        session.offerOf(alice.getUniqueId()).setCurrency(fixture.coins, 40);
        session.notifyObservers();

        final Inventory bobsWindow = MenuWindows.shown(bob);
        assertEquals(Material.DIAMOND, bobsWindow.getItem(THEIR_FIRST_ITEM).getType());
        assertEquals(3, bobsWindow.getItem(THEIR_FIRST_ITEM).getAmount());
        assertEquals("40", text(lore(bobsWindow.getItem(THEIR_COIN), 1).children().getLast()));
        assertEquals("40", text(lore(MenuWindows.shown(alice).getItem(OWN_COIN), 1).children().getLast()));
    }

    @Test
    void acceptingLightsYourSideAndBothAcceptingStartsTheCountdown() {
        final TradeSession session = startTrade();

        MenuWindows.click(alice, ACCEPT, ClickType.LEFT);

        assertEquals(Material.YELLOW_CONCRETE, MenuWindows.shown(alice).getItem(ACCEPT).getType(), "waiting on Bob");
        assertEquals(Material.LIME_STAINED_GLASS_PANE, MenuWindows.shown(alice).getItem(37).getType());
        assertEquals(Material.LIME_STAINED_GLASS_PANE, MenuWindows.shown(bob).getItem(41).getType(), "Bob sees it too");
        assertEquals("core.trade.button.status.they-accepted", key(lore(MenuWindows.shown(bob).getItem(STATUS), 2)));

        MenuWindows.click(bob, ACCEPT, ClickType.LEFT);

        assertEquals(TradeState.ACKNOWLEDGING, session.getState());
        assertEquals(Material.RED_CONCRETE, MenuWindows.shown(alice).getItem(ACCEPT).getType());
        assertEquals("core.trade.button.status.settling",
                key(MenuWindows.shown(alice).getItem(STATUS).getItemMeta().displayName()));

        MenuWindows.click(alice, ACCEPT, ClickType.LEFT);

        assertEquals(TradeState.NEGOTIATING, session.getState(), "backing out stops the countdown");
        assertEquals(Material.LIME_CONCRETE, MenuWindows.shown(alice).getItem(ACCEPT).getType());
    }

    @Test
    void askingForMoreShowsABellOnTheOtherSideUntilSomethingChanges() {
        final TradeSession session = startTrade();

        MenuWindows.click(bob, NUDGE, ClickType.LEFT);

        assertEquals(Material.BELL, MenuWindows.shown(alice).getItem(NOTICE).getType());
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, MenuWindows.shown(bob).getItem(NOTICE).getType(),
                "the asker sees no bell");

        session.offerOf(alice.getUniqueId()).setCurrency(fixture.coins, 10);
        MenuWindows.click(alice, OWN_COIN, ClickType.RIGHT);

        assertEquals(0, session.offerOf(alice.getUniqueId()).getCurrency(fixture.coins), "right click takes it back");
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, MenuWindows.shown(alice).getItem(NOTICE).getType());
    }

    @Test
    void onceBothHaveAcceptedCoinsCanNotBeTakenOffTheTable() {
        final TradeSession session = startTrade();
        session.accept(alice.getUniqueId());
        session.accept(bob.getUniqueId());

        MenuWindows.click(alice, OWN_COIN, ClickType.RIGHT);

        assertEquals(TradeState.ACKNOWLEDGING, session.getState(), "coins can't move once both accepted");
    }

    @Test
    void denyingOrClosingTheWindowCancelsTheTradeForBoth() {
        final List<TradeCancelReason> reasons = cancellations();
        TradeSession session = startTrade();
        session.offerOf(alice.getUniqueId()).getItems().setItem(null, 0, new ItemStack(Material.EMERALD, 2));

        MenuWindows.click(bob, DENY, ClickType.LEFT);

        assertFalse(session.isActive());
        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(alice));
        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(bob));
        assertTrue(alice.getInventory().contains(Material.EMERALD, 2), "Alice gets her emeralds back");

        session = startTrade();
        alice.closeInventory();

        assertFalse(session.isActive());
        assertEquals(List.of(TradeCancelReason.CANCELLED, TradeCancelReason.CLOSED), reasons);
    }

    /** Alice asks Bob from the broker and Bob accepts from his list. */
    private TradeSession startTrade() {
        manager.openBroker(bob);
        manager.request(alice, bob);
        manager.tick();
        MenuWindows.click(bob, FIRST_REQUEST, ClickType.LEFT);
        final TradeSession session = manager.getSession(alice.getUniqueId());
        assertNotNull(session);
        return session;
    }

    private List<TradeCancelReason> cancellations() {
        final List<TradeCancelReason> reasons = new ArrayList<>();
        server.getPluginManager().registerEvent(TradeCancelledEvent.class, mock(Listener.class),
                EventPriority.NORMAL,
                (listener, event) -> {
                    // Every custom event shares one handler list, so the others come through here too
                    if (event instanceof TradeCancelledEvent cancelled) {
                        reasons.add(cancelled.getReason());
                    }
                },
                MockBukkit.createMockPlugin());
        return reasons;
    }

    private static Component lore(ItemStack item, int line) {
        return item.getItemMeta().lore().get(line);
    }

    private static String key(Component component) {
        return ((TranslatableComponent) component).key();
    }

    private static String text(Component component) {
        return component instanceof TextComponent text ? text.content() : "";
    }
}
