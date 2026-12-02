package me.mykindos.betterpvp.game.framework.model.setting.hotbar;

import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.game.framework.manager.RoleSelectorManager;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static me.mykindos.betterpvp.game.framework.model.setting.hotbar.HotBarLayoutTest.build;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Each player has one layout per build, starting from the default kit, and applying it fills their inventory slot for
 * slot with exactly what it lists.
 */
@DisplayName("Hotbar layouts")
class HotBarLayoutManagerTest {

    private final BuildManager buildManager = mock(BuildManager.class);
    private final RoleSelectorManager roles = mock(RoleSelectorManager.class);
    private final ItemRegistry itemRegistry = mock(ItemRegistry.class);
    private final ItemFactory itemFactory = mock(ItemFactory.class, RETURNS_DEEP_STUBS);
    /** The material each registered item turns into, so the applied inventory says which item went where. */
    private final Map<BaseItem, Material> materials = new HashMap<>();
    private ServerMock server;
    private HotBarLayoutManager manager;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        register(HotBarItem.STANDARD_SWORD, Material.IRON_SWORD);
        register(HotBarItem.STANDARD_AXE, Material.IRON_AXE);
        register(HotBarItem.MUSHROOM_STEW, Material.MUSHROOM_STEW);
        register(HotBarItem.BOW, Material.BOW);
        register(HotBarItem.ARROWS, Material.ARROW);
        when(itemFactory.create(any(BaseItem.class))).thenAnswer(call -> {
            final Material material = materials.get(call.<BaseItem>getArgument(0));
            final ItemInstance instance = mock(ItemInstance.class);
            when(instance.createItemStack()).thenAnswer(ignored -> new ItemStack(material));
            return instance;
        });
        final TypedConfig<HotBarLayoutConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new HotBarLayoutConfig(10));
        manager = new HotBarLayoutManager(mock(Database.class, RETURNS_DEEP_STUBS), mock(ClientManager.class,
                RETURNS_DEEP_STUBS), roles, itemFactory, itemRegistry, config, buildManager);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a build without a saved layout gets the default kit, and keeps the same layout after")
    void unsavedBuildsGetTheDefault() {
        final PlayerMock player = server.addPlayer();
        final RoleBuild build = build(Role.KNIGHT, 1);

        final HotBarLayout layout = manager.getLayout(player, build);

        assertEquals(HotBarLayoutManager.getDefaultHotbarLayout(build, 10).getLayout(), layout.getLayout());
        assertSame(layout, manager.getLayout(player, build));
    }

    @Test
    @DisplayName("each build of a role keeps its own layout")
    void eachBuildHasItsOwn() {
        final PlayerMock player = server.addPlayer();

        final HotBarLayout first = manager.getLayout(player, build(Role.KNIGHT, 1));
        final HotBarLayout second = manager.getLayout(player, build(Role.KNIGHT, 2));
        first.removeSlot(0);

        assertNotSame(first, second);
        assertEquals(HotBarItem.STANDARD_SWORD, second.getSlot(0).orElseThrow());
    }

    @Test
    @DisplayName("resetting a build puts its default kit back")
    void resettingRestoresTheDefault() {
        final PlayerMock player = server.addPlayer();
        final RoleBuild build = build(Role.KNIGHT, 1);
        final HotBarLayout layout = manager.getLayout(player, build);
        layout.removeSlot(0);
        layout.setSlot(20, HotBarItem.ENERGY_APPLE);

        manager.resetLayout(player, build);

        assertEquals(HotBarLayoutManager.getDefaultHotbarLayout(build, 10).getLayout(), layout.getLayout());
    }

    @Test
    @DisplayName("applying a layout fills the inventory slot for slot and empties every other slot")
    void applyingFillsTheInventory() {
        final PlayerMock player = server.addPlayer();
        activeBuild(player, build(Role.RANGER, 1));
        player.getInventory().setItem(20, new ItemStack(Material.DIRT));

        manager.applyPlayerLayout(player);

        assertEquals(Material.IRON_SWORD, player.getInventory().getItem(0).getType());
        assertEquals(Material.BOW, player.getInventory().getItem(2).getType());
        assertEquals(Material.ARROW, player.getInventory().getItem(3).getType());
        assertEquals(32, player.getInventory().getItem(3).getAmount());
        assertEquals(Material.MUSHROOM_STEW, player.getInventory().getItem(7).getType());
        assertNull(player.getInventory().getItem(8));
        assertNull(player.getInventory().getItem(20));
    }

    @Test
    @DisplayName("an applied layout follows the player's edits to it")
    void applyingFollowsEdits() {
        final PlayerMock player = server.addPlayer();
        final RoleBuild build = build(Role.KNIGHT, 1);
        activeBuild(player, build);
        manager.getLayout(player, build).removeSlot(1);

        manager.applyPlayerLayout(player);

        assertNull(player.getInventory().getItem(1));
        assertEquals(Material.IRON_SWORD, manager.getPlayerHotBarLayoutSlot(player, 0).getType());
        assertNull(manager.getPlayerHotBarLayoutSlot(player, 1));
    }

    private void activeBuild(PlayerMock player, RoleBuild build) {
        final Role role = build.getRole();
        final GamerBuilds builds = mock(GamerBuilds.class);
        when(builds.getActiveBuild(role)).thenReturn(build);
        when(buildManager.getObject(any(UUID.class))).thenReturn(Optional.of(builds));
        when(roles.getRole(player)).thenReturn(role);
    }

    private void register(HotBarItem item, Material material) {
        final BaseItem baseItem = mock(BaseItem.class);
        materials.put(baseItem, material);
        when(itemRegistry.getItem(item.getNamespacedKey())).thenReturn(baseItem);
        when(itemFactory.getItemRegistry().getItem(item.getNamespacedKey())).thenReturn(baseItem);
    }

}
