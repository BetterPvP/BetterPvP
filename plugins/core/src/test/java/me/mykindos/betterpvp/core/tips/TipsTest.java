package me.mykindos.betterpvp.core.tips;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.coretips.CoreTipListener;
import me.mykindos.betterpvp.core.coretips.tips.CraftingTip;
import me.mykindos.betterpvp.core.coretips.tips.TipsTip;
import me.mykindos.betterpvp.core.tips.commands.SendTipCommand;
import me.mykindos.betterpvp.core.tips.commands.TipCommand;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Which tips a player can be shown, how often, and the commands that send them on request. */
class TipsTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.builder()
            .flattener(ComponentFlattener.basic().toBuilder()
                    .mapper(TranslatableComponent.class, TranslatableComponent::key)
                    .build())
            .build();

    private final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
    private final Core core = mock(Core.class);
    private final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final Gamer gamer = mock(Gamer.class);
    private final Client client = mock(Client.class);
    private final TipManager tips = new TipManager();
    private final List<TipEvent> fired = new CopyOnWriteArrayList<>();
    private ServerMock server;
    private PlayerMock player;
    private CraftingTip crafting;
    private TipsTip tipsTip;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer("Steve");
        when(core.getConfig()).thenReturn(config);
        when(core.getName()).thenReturn("Core");
        when(core.isEnabled()).thenReturn(true);
        when(clientManager.search().online(player)).thenReturn(client);
        when(client.getGamer()).thenReturn(gamer);
        when(client.getProperty(ClientProperty.TIPS_ENABLED)).thenReturn(Optional.empty());
        crafting = make(CraftingTip.class, core);
        tipsTip = make(TipsTip.class, core);
        tips.registerTip(core, crafting);
        tips.registerTip(core, tipsTip);
        // The listener is a mock, so the tip packages' feature scan doesn't find a listener class in them
        server.getPluginManager().registerEvent(TipEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> fired.add((TipEvent) event), MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aTipWritesItsDefaultsAndAReloadPicksUpAnEdit() {
        assertTrue(crafting.isEnabled());
        assertEquals(2, config.getInt("tips.tipstip.weight"));
        verify(core, times(2)).saveConfig();

        config.set("tips.craftingtip.enabled", false);
        config.set("tips.tipstip.weight", 9);
        tips.reloadTips(mock(Core.class));
        assertTrue(crafting.isEnabled(), "another plugin's reload leaves the tip alone");

        tips.reloadTips(core);

        assertFalse(crafting.isEnabled());
        assertEquals(9, tipsTip.getWeight());
        assertEquals(2, tips.getTips().size());
    }

    @Test
    void aTipIsPickedFromTheEnabledOnesAndTheClockRestarts() {
        config.set("tips.tipstip.enabled", false);
        tips.reloadTips(core);
        final TipEvent event = new TipEvent(player, gamer);

        make(CoreTipListener.class, tips).onTip(event);
        listener().onTip(event);

        assertEquals(2, event.getTipList().size(), "the crafting tip, once from each listener");
        assertTrue(plain(player.nextComponentMessage()).isEmpty(), "spaced from what came before");
        assertTrue(drain().contains("core.tip.craftingtip"));
        verify(gamer).setLastTipNow();
    }

    @Test
    void withNoTipToShowNothingIsSentAndTheClockKeepsRunning() {
        config.set("tips.tipstip.enabled", false);
        config.set("tips.craftingtip.enabled", false);
        tips.reloadTips(core);

        listener().onTip(new TipEvent(player, gamer));
        final TipEvent cancelled = new TipEvent(player, gamer);
        cancelled.setCancelled(true);
        tips.reloadTips(core);
        listener().onTip(cancelled);

        assertEquals("", drain());
        verify(gamer, never()).setLastTipNow();
    }

    @Test
    void aTipIsDueOnlyOnceTheGapHasPassedAndOnlyForPlayersWhoWantThem() throws InterruptedException {
        // Tips are called off the main thread, so the refusals go first and the one tip that does go out is awaited
        when(gamer.getLastTip()).thenReturn(System.currentTimeMillis());
        listener().tipSender();

        when(gamer.getLastTip()).thenReturn(0L);
        when(client.getProperty(ClientProperty.TIPS_ENABLED)).thenReturn(Optional.of(false));
        listener().tipSender();

        when(client.getProperty(ClientProperty.TIPS_ENABLED)).thenReturn(Optional.of(true));
        listener().tipSender();

        awaitTips(1);
    }

    @Test
    void joiningStartsTheGapBeforeTheFirstTip() {
        final ClientJoinEvent join = mock(ClientJoinEvent.class);
        when(join.getClient()).thenReturn(client);

        listener().onClientLogin(join);

        verify(gamer).setLastTipNow();
    }

    @Test
    void tipAsksForUpToTwentyTips() throws InterruptedException {
        final TipCommand command = make(TipCommand.class, core, clientManager);

        command.execute(player, client, "21");
        assertTrue(drain().contains("core.command.tip.limit"));
        command.execute(player, client);
        command.execute(player, client, "3");

        awaitTips(4);
    }

    @Test
    void sendTipSendsANamedTipToAnotherPlayer() {
        final PlayerMock staff = server.addPlayer("Alex");
        final SendTipCommand command = make(SendTipCommand.class, tips);

        command.execute(staff, client, "Steve");
        assertTrue(drain(staff).contains("core.command.sendtip.usage"));
        command.execute(staff, client, "Nobody", "craftingtip");
        assertTrue(drain(staff).contains("core.command.sendtip.target.invalid"));
        command.execute(staff, client, "Steve", "nosuchtip");
        assertTrue(drain(staff).contains("core.command.sendtip.tip.invalid"));
        assertEquals("", drain());

        command.execute(staff, client, "Steve", "CraftingTip");

        assertTrue(drain().contains("core.tip.craftingtip"));
        assertTrue(drain(staff).contains("core.command.sendtip.sent"));
        assertEquals(List.of("craftingtip"), command.processTabComplete(staff, new String[]{"Steve", "cr"}));
        assertEquals(List.of("craftingtip", "tipstip"), command.processTabComplete(staff, new String[]{"Steve", ""}));
    }

    /** Waits for the tips called off the main thread, then checks no more than {@code expected} went out. */
    private void awaitTips(int expected) throws InterruptedException {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (fired.size() < expected && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        Thread.sleep(100);
        assertEquals(expected, fired.size());
    }

    private TipListener listener() {
        @SuppressWarnings("unchecked") final TypedConfig<TipConfig> tipConfig = mock(TypedConfig.class);
        when(tipConfig.get()).thenReturn(new TipConfig(150));
        return make(TipListener.class, core, clientManager, tips, tipConfig);
    }

    private String drain() {
        return drain(player);
    }

    private static String drain(PlayerMock who) {
        final StringBuilder text = new StringBuilder();
        for (Component message = who.nextComponentMessage(); message != null; message = who.nextComponentMessage()) {
            text.append(plain(message));
        }
        return text.toString();
    }

    private static String plain(Component component) {
        return component == null ? "" : PLAIN.serialize(component);
    }

    /** Builds a class through its injected constructor, which is package-private. */
    @SuppressWarnings("unchecked")
    private static <T> T make(Class<T> type, Object... arguments) {
        try {
            final Constructor<?> constructor = type.getDeclaredConstructors()[0];
            constructor.setAccessible(true);
            return (T) constructor.newInstance(arguments);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
