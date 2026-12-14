package me.mykindos.betterpvp.core.repair;

import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.renderer.ItemNameRenderer;
import me.mykindos.betterpvp.core.locale.TranslationService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Right-clicking a stonecutter salvages the held gear into reinforcements")
class SalvageStationListenerTest {

    // The confirmation menu's first yes button
    private static final int YES = 10;
    // The item in the middle that holds the description
    private static final int TITLE = 22;

    private final ItemFactory items = mock(ItemFactory.class);
    private final SalvageService salvage = mock(SalvageService.class);
    private final BaseItem reinforcement = mock(BaseItem.class);
    private ServerMock server;
    private PlayerMock player;
    private Block stonecutter;
    private SalvageStationListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer();
        stonecutter = player.getWorld().getBlockAt(0, 64, 0);
        stonecutter.setType(Material.STONECUTTER);
        when(salvage.resolve(any(), any())).thenReturn(Optional.empty());
        final ItemInstance produced = named("Ingot");
        when(produced.createItemStack()).thenAnswer(invocation -> new ItemStack(Material.IRON_INGOT));
        when(items.create(reinforcement)).thenReturn(produced);
        listener = new SalvageStationListener(items, salvage);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("ordinary gear is used up and its reinforcements land in the inventory, with a message")
    void ordinaryGearIsSalvaged() {
        final ItemStack sword = hold(Material.IRON_SWORD, ItemRarity.RARE, null);

        final PlayerInteractEvent event = click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);

        assertTrue(event.isCancelled());
        assertEquals(0, sword.getAmount());
        assertEquals(3, ingots());
        assertNotNull(player.nextComponentMessage());
    }

    @Test
    @DisplayName("epic gear asks first, and confirming uses it up for the reinforcements shown")
    void epicGearAsksAndConfirmingSalvages() {
        final ItemStack sword = hold(Material.DIAMOND_SWORD, ItemRarity.EPIC, null);

        click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);

        assertEquals(1, sword.getAmount(), "Nothing is salvaged until the player confirms");
        assertEquals(Material.LIME_CONCRETE, MenuWindows.shown(player).getItem(YES).getType());

        MenuWindows.click(player, YES, ClickType.LEFT);

        assertEquals(0, sword.getAmount());
        assertEquals(3, ingots());
        assertNotNull(player.nextComponentMessage());
    }

    @Test
    @DisplayName("the confirmation names the gear and what it gives in the player's language")
    void confirmationIsTranslated() {
        TranslationService.translator().registerBundle(getClass().getClassLoader(), "translations.core");
        hold(Material.DIAMOND_SWORD, ItemRarity.EPIC, null);

        click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);

        final List<Component> lore = MenuWindows.shown(player).getItem(TITLE).lore();
        assertNotNull(lore);
        assertEquals(List.of("core.salvage.confirm.1", "core.salvage.confirm.2"),
                lore.stream().map(SalvageStationListenerTest::firstKey).toList());
    }

    private static String firstKey(Component component) {
        if (component instanceof TranslatableComponent translatable) {
            return translatable.key();
        }
        return component.children().stream().map(SalvageStationListenerTest::firstKey)
                .filter(Objects::nonNull).findFirst().orElse(null);
    }

    @Test
    @DisplayName("declining the confirmation keeps the gear")
    void decliningKeepsTheGear() {
        final ItemStack sword = hold(Material.DIAMOND_SWORD, ItemRarity.LEGENDARY, null);
        click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);

        MenuWindows.click(player, 14, ClickType.LEFT);

        assertEquals(1, sword.getAmount());
        assertEquals(0, ingots());
    }

    @Test
    @DisplayName("attuned pristine gear asks too, and swapping items before confirming salvages nothing")
    void swappingBeforeConfirmingSalvagesNothing() {
        final ItemStack sword = hold(Material.IRON_SWORD, ItemRarity.RARE,
                new PurityComponent(ItemPurity.PRISTINE, true));
        click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);
        assertEquals(1, sword.getAmount());

        player.getInventory().setItemInMainHand(new ItemStack(Material.DIRT));
        MenuWindows.click(player, YES, ClickType.LEFT);

        assertEquals(1, sword.getAmount());
        assertEquals(1, player.getInventory().getItemInMainHand().getAmount());
        assertEquals(0, ingots());
        assertNotNull(player.nextComponentMessage());
    }

    @Test
    @DisplayName("an attuned item below pristine, or a pristine one not yet attuned, salvages straight away")
    void lesserPurityDoesNotAsk() {
        final ItemStack attuned = hold(Material.IRON_SWORD, ItemRarity.RARE, new PurityComponent(ItemPurity.FRAGILE, true));
        click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);
        assertEquals(0, attuned.getAmount());

        final ItemStack unattuned = hold(Material.IRON_SWORD, ItemRarity.RARE,
                new PurityComponent(ItemPurity.PRISTINE, false));
        click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);
        assertEquals(0, unattuned.getAmount());
    }

    @Test
    @DisplayName("an empty hand, an unknown item or gear that can't be salvaged is told to hold gear")
    void otherHandsAreTold() {
        click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);
        assertNotNull(player.nextComponentMessage());

        player.getInventory().setItemInMainHand(new ItemStack(Material.DIRT));
        when(items.fromItemStack(any())).thenReturn(Optional.empty());
        click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);
        assertNotNull(player.nextComponentMessage());

        final ItemInstance stick = mock(ItemInstance.class);
        when(items.fromItemStack(any())).thenReturn(Optional.of(stick));
        click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter);
        assertNotNull(player.nextComponentMessage());
        assertEquals(1, player.getInventory().getItemInMainHand().getAmount());
    }

    @Test
    @DisplayName("other blocks, left clicks and the off hand are left alone")
    void otherClicksAreLeftAlone() {
        hold(Material.IRON_SWORD, ItemRarity.RARE, null);
        final Block dirt = stonecutter.getRelative(BlockFace.UP);
        dirt.setType(Material.DIRT);

        assertFalse(click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, dirt).isCancelled());
        assertFalse(click(Action.LEFT_CLICK_BLOCK, EquipmentSlot.HAND, stonecutter).isCancelled());
        assertFalse(click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.OFF_HAND, stonecutter).isCancelled());
        verify(salvage, never()).resolve(any(), any());
    }

    private int ingots() {
        return player.getInventory().all(Material.IRON_INGOT).values().stream().mapToInt(ItemStack::getAmount).sum();
    }

    private ItemStack hold(Material material, ItemRarity tier, PurityComponent purity) {
        player.getInventory().setItemInMainHand(new ItemStack(material));
        final ItemStack held = player.getInventory().getItemInMainHand();
        final ItemInstance source = named("Sword");
        when(source.getComponent(PurityComponent.class)).thenReturn(Optional.ofNullable(purity));
        final ItemInstance preview = named("Ingot");
        when(items.createPreview(reinforcement)).thenReturn(preview);
        when(items.fromItemStack(any())).thenReturn(Optional.of(source));
        when(salvage.resolve(any(), any())).thenReturn(Optional.of(new SalvagePlan(source, reinforcement, tier, 3)));
        return held;
    }

    private static ItemInstance named(String name) {
        final ItemNameRenderer renderer = mock(ItemNameRenderer.class);
        when(renderer.createName(any())).thenReturn(Component.text(name));
        final BaseItem base = mock(BaseItem.class);
        when(base.getItemNameRenderer()).thenReturn(renderer);
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getBaseItem()).thenReturn(base);
        return instance;
    }

    private PlayerInteractEvent click(Action action, EquipmentSlot hand, Block block) {
        final PlayerInteractEvent event = new PlayerInteractEvent(player, action, player.getInventory().getItemInMainHand(),
                block, BlockFace.UP, hand);
        listener.onInteract(event);
        return event;
    }
}
