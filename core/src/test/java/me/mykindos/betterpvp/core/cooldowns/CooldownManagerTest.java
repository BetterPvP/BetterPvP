package me.mykindos.betterpvp.core.cooldowns;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.death.events.CustomDeathMessageEvent;
import me.mykindos.betterpvp.core.cooldowns.events.CooldownEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import me.mykindos.betterpvp.core.utilities.model.display.actionbar.ActionBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pins what CooldownManager does before it is split (CLANS-121). */
@DisplayName("Cooldowns")
class CooldownManagerTest {

    private ServerMock server;
    private PlayerMock player;
    private ActionBar actionBar;
    private Gamer gamer;
    private ItemFactory itemFactory;
    private CooldownManager cooldowns;

    @BeforeEach
    void start() {
        server = MockBukkit.mock();
        player = server.addPlayer();

        actionBar = mock(ActionBar.class);
        gamer = mock(Gamer.class);
        when(gamer.getActionBar()).thenReturn(actionBar);
        final Client client = mock(Client.class);
        when(client.getGamer()).thenReturn(gamer);
        when(client.getProperty(any(Enum.class))).thenReturn(Optional.empty());

        final ClientManager clientManager = mock(ClientManager.class, Mockito.RETURNS_DEEP_STUBS);
        when(clientManager.search().online(player)).thenReturn(client);
        itemFactory = mock(ItemFactory.class, Mockito.RETURNS_DEEP_STUBS);

        cooldowns = new CooldownManager(clientManager, itemFactory);
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a cooldown refuses a second use while it runs, and informs once each time it refuses")
    void refusesWhileCoolingDown() {
        assertTrue(cooldowns.use(player, "Blink", 10, true));
        assertTrue(cooldowns.hasCooldown(player, "Blink"));
        assertNull(player.nextComponentMessage());

        assertFalse(cooldowns.use(player, "Blink", 10, true));
        assertNotNull(player.nextComponentMessage());
        assertNull(player.nextComponentMessage());

        assertFalse(cooldowns.use(player, "Blink", 10, false));
        assertNull(player.nextComponentMessage());

        assertFalse(cooldowns.hasCooldown(player, "Flash"));
    }

    @Test
    @DisplayName("an operator in creative is never put on cooldown")
    void creativeOperator() {
        player.setOp(true);
        player.setGameMode(GameMode.CREATIVE);

        assertTrue(cooldowns.use(player, "Blink", 10, true));
        assertTrue(cooldowns.use(player, "Blink", 10, true));
        assertFalse(cooldowns.hasCooldown(player, "Blink"));
    }

    @Test
    @DisplayName("a cancelled cooldown event leaves the ability ready")
    void cancelledEvent() {
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void cancel(CooldownEvent event) {
                event.setCancelled(true);
            }
        }, MockBukkit.createMockPlugin());

        assertFalse(cooldowns.use(player, "Blink", 10, true));
        assertFalse(cooldowns.hasCooldown(player, "Blink"));
    }

    @Test
    @DisplayName("reducing a cooldown takes seconds off what is left, and does nothing to one that isn't running")
    void reduce() {
        cooldowns.use(player, "Blink", 10, false);
        cooldowns.reduceCooldown(player, "Blink", 4);

        final Cooldown reduced = cooldowns.getAbilityRecharge(player, "Blink");
        assertEquals(6, reduced.getRemaining(), 0.2);
        assertEquals(10_000, reduced.getSeconds(), 0.001);

        cooldowns.reduceCooldown(player, "Flash", 4);
        assertNull(cooldowns.getAbilityRecharge(player, "Flash"));

        cooldowns.reduceCooldown(player, "Blink", -5);
        assertEquals(6, cooldowns.getAbilityRecharge(player, "Blink").getRemaining(), 0.2);
    }

    @Test
    @DisplayName("removing a cooldown runs its expiry once, and tells the player unless silent")
    void remove() {
        final AtomicInteger expired = new AtomicInteger();
        cooldowns.use(player, "Blink", 10, false, true, false, null, 1, cooldown -> expired.incrementAndGet());

        cooldowns.removeCooldown(player, "Blink", true);
        assertEquals(1, expired.get());
        assertFalse(cooldowns.hasCooldown(player, "Blink"));
        assertNull(player.nextComponentMessage());

        cooldowns.removeCooldown(player, "Blink", false);
        assertEquals(1, expired.get());

        cooldowns.use(player, "Flash", 10, false);
        cooldowns.removeCooldown(player, "Flash", false);
        assertNotNull(player.nextComponentMessage());
    }

    @Test
    @DisplayName("an expired cooldown is cleared once, runs its expiry once, and informs when asked to")
    void expiry() {
        final AtomicInteger expired = new AtomicInteger();
        cooldowns.use(player, "Blink", 0, true, true, false, null, 1, cooldown -> expired.incrementAndGet());
        cooldowns.use(player, "Flash", 60, false);

        cooldowns.processCooldowns();
        assertEquals(1, expired.get());
        assertFalse(cooldowns.hasCooldown(player, "Blink"));
        assertTrue(cooldowns.hasCooldown(player, "Flash"));
        assertNotNull(player.nextComponentMessage());

        cooldowns.processCooldowns();
        assertEquals(1, expired.get());

        cooldowns.removeCooldown(player, "Flash", true);
        cooldowns.processCooldowns();
        assertTrue(cooldowns.getObject(player.getUniqueId().toString()).isEmpty());
    }

    @Test
    @DisplayName("dying clears only the cooldowns marked to clear on death")
    void death() {
        cooldowns.use(player, "Blink", 60, false, true);
        cooldowns.use(player, "Recall", 60, false, false);

        final CustomDeathMessageEvent event = mock(CustomDeathMessageEvent.class);
        when(event.getKilled()).thenReturn(player);
        new CooldownListener(cooldowns, mock(EffectManager.class)).onDeath(event);

        assertFalse(cooldowns.hasCooldown(player, "Blink"));
        assertTrue(cooldowns.hasCooldown(player, "Recall"));
    }

    @Test
    @DisplayName("the action bar is added only when asked for, at the given priority")
    void actionBar() {
        cooldowns.use(player, "Blink", 10, false, true, false, gamer -> true, 7);
        verify(actionBar).add(Mockito.eq(7), any());

        cooldowns.use(player, "Flash", 10, false, true, false, false);
        cooldowns.use(player, "Dash", 10, false, true, false, (Predicate<Gamer>) null);
        verify(actionBar, Mockito.times(2)).add(anyInt(), any());
    }

    @Test
    @DisplayName("the sibling action bar shows whichever sibling is soonest ready, and only while the item is held")
    @SuppressWarnings("unchecked")
    void siblingActionBar() {
        final BaseItem wand = mock(BaseItem.class);
        when(itemFactory.getItemRegistry().getKey(wand)).thenReturn(new NamespacedKey("test", "wand"));

        cooldowns.registerDisplayName("wand-alpha", Component.text("Alpha"));
        cooldowns.registerDisplayName("wand-beta", Component.text("Beta"));
        final List<String> siblings = List.of("wand-alpha", "wand-beta");
        assertTrue(cooldowns.useWithSiblingActionBar(player, "wand-alpha", 30, false, true, false, wand, siblings, 5));
        assertTrue(cooldowns.useWithSiblingActionBar(player, "wand-beta", 5, false, true, false, wand, siblings, 5));
        assertFalse(cooldowns.useWithSiblingActionBar(player, "wand-beta", 5, false, true, false, wand, siblings, 5));

        final ArgumentCaptor<DisplayObject<Component>> added = ArgumentCaptor.forClass(DisplayObject.class);
        verify(actionBar, Mockito.times(2)).add(Mockito.eq(5), added.capture());
        final DisplayObject<Component> bar = added.getValue();

        assertNull(bar.getProvider().apply(gamer));

        player.getEquipment().setItemInMainHand(heldItem("test:wand"));
        final String shown = PlainTextComponentSerializer.plainText().serialize(bar.getProvider().apply(gamer));
        assertTrue(shown.startsWith("Beta"), shown);

        player.getEquipment().setItemInMainHand(heldItem("test:other"));
        assertNull(bar.getProvider().apply(gamer));
    }

    @Test
    @DisplayName("an unregistered item still gets its cooldown, without a sibling action bar")
    void siblingActionBarUnregistered() {
        final BaseItem unknown = mock(BaseItem.class);
        when(itemFactory.getItemRegistry().getKey(unknown)).thenReturn(null);

        assertTrue(cooldowns.useWithSiblingActionBar(player, "Blink", 10, false, true, false, unknown, List.of("Blink"), 5));
        assertTrue(cooldowns.hasCooldown(player, "Blink"));
        verify(actionBar, never()).add(anyInt(), any());
    }

    private ItemStack heldItem(String key) {
        final ItemStack item = new ItemStack(Material.STICK);
        final ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING, key);
        item.setItemMeta(meta);
        return item;
    }
}
