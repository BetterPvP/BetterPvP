package me.mykindos.betterpvp.core.combat.weapon.listeners;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.combatlog.events.PlayerCombatLogEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.events.items.SpecialItemLootEvent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemInstanceView;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.loot.LootContext;
import me.mykindos.betterpvp.core.loot.LootSource;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Legendary weapons: one dropping as loot is announced to every player, and a player carrying anything legendary who
 * logs out in combat stays logged for good.
 */
class WeaponListenerTest {

    private ServerMock server;
    private PlayerMock player;
    private final ItemFactory items = mock(ItemFactory.class);
    private WeaponListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer("Steve");
        when(items.fromItemStack(any(ItemStack.class))).thenAnswer(call -> {
            final ItemStack stack = call.getArgument(0);
            return switch (stack.getType()) {
                case NETHERITE_SWORD -> Optional.of(item(ItemRarity.LEGENDARY, mock(WeaponItem.class)));
                case IRON_SWORD -> Optional.of(item(ItemRarity.RARE, mock(WeaponItem.class)));
                default -> Optional.empty();
            };
        });
        listener = new WeaponListener(items, mock(CooldownManager.class), mock(EnergyService.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A legendary weapon dropping is announced with where it came from")
    void legendaryDropIsAnnounced() {
        final ItemInstance blade = item(ItemRarity.LEGENDARY, mock(WeaponItem.class));

        listener.onSpecialItemDrop(drop(blade));

        final String announcement = PlainTextComponentSerializer.plainText().serialize(player.nextComponentMessage());
        assertTrue(announcement.startsWith("Announcement> Fishing dropped a legendary"), announcement);
    }

    @Test
    @DisplayName("A source named by a translation key is announced in the language of the player")
    void translatedSourceIsAnnouncedByName() {
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(getClass().getClassLoader(), "translations.core");
        final ItemInstance blade = item(ItemRarity.LEGENDARY, mock(WeaponItem.class));

        listener.onSpecialItemDrop(drop(blade, LootSource.of("core.settler.rarity.legendary", "entity:boss")));

        final Component sent = Translations.render(player.nextComponentMessage(), Locale.GERMAN);
        final String announcement = PlainTextComponentSerializer.plainText().serialize(sent);
        assertTrue(announcement.startsWith("Announcement> Legendär dropped a legendary"), announcement);
    }

    @Test
    @DisplayName("A weapon below legendary, or a legendary item that isn't a weapon, is not announced")
    void otherDropsAreQuiet() {
        listener.onSpecialItemDrop(drop(item(ItemRarity.EPIC, mock(WeaponItem.class))));
        listener.onSpecialItemDrop(drop(item(ItemRarity.MYTHICAL, mock(BaseItem.class))));

        assertNull(player.nextComponentMessage());
    }

    @Test
    @DisplayName("Logging out in combat with a legendary item can't be safe and lasts for good, and other gear is ignored")
    void legendaryCombatLog() {
        final String id = player.getUniqueId().toString();
        final Client client = new Client(1, new Gamer(1, id), id, "Steve", Rank.PLAYER);
        player.getInventory().addItem(new ItemStack(Material.IRON_SWORD), new ItemStack(Material.DIRT));
        final PlayerCombatLogEvent ordinary = new PlayerCombatLogEvent(client, player);
        listener.onCombatLog(ordinary);
        assertTrue(ordinary.isSafe());
        assertEquals(10_000, ordinary.getDuration());

        player.getInventory().addItem(new ItemStack(Material.NETHERITE_SWORD));
        final PlayerCombatLogEvent carrying = new PlayerCombatLogEvent(client, player);
        final long before = System.currentTimeMillis();
        listener.onCombatLog(carrying);
        assertFalse(carrying.isSafe());
        assertTrue(carrying.getDuration() >= before);
    }

    private SpecialItemLootEvent drop(ItemInstance item) {
        return drop(item, LootSource.of("Fishing", "fishing"));
    }

    private SpecialItemLootEvent drop(ItemInstance item, LootSource source) {
        final LootContext context = mock(LootContext.class);
        when(context.getLocation()).thenReturn(player.getLocation());
        return new SpecialItemLootEvent(context, item, source);
    }

    private static ItemInstance item(ItemRarity rarity, BaseItem base) {
        final ItemInstance item = mock(ItemInstance.class);
        final ItemInstanceView view = mock(ItemInstanceView.class);
        when(view.getName()).thenReturn(Component.text("Blade"));
        // No stack to hover, as MockBukkit can't turn an item into a hover event
        when(view.get()).thenReturn(null);
        when(item.getView()).thenReturn(view);
        when(item.getRarity()).thenReturn(rarity);
        when(item.getBaseItem()).thenReturn(base);
        return item;
    }
}
