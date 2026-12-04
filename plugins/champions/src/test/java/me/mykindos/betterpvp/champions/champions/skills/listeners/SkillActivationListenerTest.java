package me.mykindos.betterpvp.champions.champions.skills.listeners;

import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevels;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggleSkill;
import me.mykindos.betterpvp.champions.effects.ChampionsEffectTypes;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseInteractSkillEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseToggleSkillEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * Which click or drop uses which skill, and at what level: a right click with a skill weapon uses the build's skill for
 * that weapon, a booster weapon and a skill boost raise the level, and dropping a weapon toggles the build's toggle
 * skills. Doors, logs and sponges keep their clicks.
 */
@DisplayName("Clicking and dropping to use a skill")
class SkillActivationListenerTest {

    private final BuildManager builds = mock(BuildManager.class);
    private final RoleManager roles = mock(RoleManager.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final RoleBuild build = mock(RoleBuild.class);
    private final List<BuildSkill> activeSkills = new ArrayList<>();
    private final List<PlayerUseSkillEvent> used = new ArrayList<>();
    private ServerMock server;
    private MockedStatic<JavaPlugin> core;
    private PlayerMock player;
    private SkillActivationListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The skill boost effect types look Core up when they are first loaded
        core = Mockito.mockStatic(JavaPlugin.class);
        core.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        player = server.addPlayer();
        when(roles.getRole(player)).thenReturn(Optional.of(Role.KNIGHT));
        final GamerBuilds gamerBuilds = mock(GamerBuilds.class);
        when(gamerBuilds.getActiveBuild(Role.KNIGHT)).thenReturn(build);
        when(builds.getObject(player.getUniqueId().toString())).thenReturn(Optional.of(gamerBuilds));
        when(build.getActiveSkills()).thenReturn(activeSkills);
        when(effects.getEffect(any(), any())).thenReturn(Optional.empty());
        final Plugin plugin = MockBukkit.createMockPlugin();
        server.getPluginManager().registerEvent(PlayerUseSkillEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (l, e) -> used.add((PlayerUseSkillEvent) e), plugin);
        listener = new SkillActivationListener(builds, roles, cooldowns, SkillLevels.standard(effects), clients, mock(ItemFactory.class),
                mock(RunningSkills.class));
    }

    @AfterEach
    void tearDown() {
        core.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("right clicking with a sword uses the build's sword skill at its level")
    void rightClickUsesTheSwordSkill() {
        final Skill skill = interactSkill(SkillType.SWORD, Action.RIGHT_CLICK_AIR);
        equip(skill, 3);
        hold(Material.IRON_SWORD, "standard_sword");

        listener.onSkillActivate(click(Action.RIGHT_CLICK_AIR));

        assertEquals(1, used.size());
        assertTrue(used.getFirst() instanceof PlayerUseInteractSkillEvent);
        assertSame(skill, used.getFirst().getSkill());
        assertEquals(3, used.getFirst().getLevel());
    }

    @Test
    @DisplayName("a booster weapon adds a level, and a skill boost adds its strength")
    void boostersRaiseTheLevel() {
        equip(interactSkill(SkillType.SWORD, Action.RIGHT_CLICK_AIR), 3);
        hold(Material.GOLDEN_SWORD, "booster_sword");
        final Effect boost = mock(Effect.class);
        when(boost.getAmplifier()).thenReturn(2);
        when(effects.getEffect(player, ChampionsEffectTypes.SWORD_SKILL_BOOST)).thenReturn(Optional.of(boost));

        listener.onSkillActivate(click(Action.RIGHT_CLICK_AIR));

        assertEquals(6, used.getFirst().getLevel());
    }

    @Test
    @DisplayName("left clicking only uses a bow's skill, never a sword's")
    void leftClicksOnlyUseBows() {
        equip(interactSkill(SkillType.SWORD, Action.LEFT_CLICK_AIR), 1);
        hold(Material.IRON_SWORD, "standard_sword");
        listener.onSkillActivate(click(Action.LEFT_CLICK_AIR));
        assertTrue(used.isEmpty());

        activeSkills.clear();
        final Skill bowSkill = interactSkill(SkillType.BOW, Action.LEFT_CLICK_AIR);
        equip(bowSkill, 2);
        hold(Material.BOW, "bow");
        listener.onSkillActivate(click(Action.LEFT_CLICK_AIR));
        assertEquals(1, used.size());
        assertSame(bowSkill, used.getFirst().getSkill());
    }

    @Test
    @DisplayName("a click the skill doesn't answer to, or one with the off hand, uses nothing")
    void otherClicksUseNothing() {
        equip(interactSkill(SkillType.SWORD, Action.RIGHT_CLICK_BLOCK), 1);
        hold(Material.IRON_SWORD, "standard_sword");

        listener.onSkillActivate(click(Action.RIGHT_CLICK_AIR));
        final PlayerInteractEvent offHand = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK,
                player.getInventory().getItemInMainHand(), null, BlockFace.UP, EquipmentSlot.OFF_HAND);
        listener.onSkillActivate(offHand);

        assertTrue(used.isEmpty());
    }

    @Test
    @DisplayName("a plain item, a player without a class, or a class without a build uses nothing")
    void noWeaponOrBuildUsesNothing() {
        equip(interactSkill(SkillType.SWORD, Action.RIGHT_CLICK_AIR), 1);
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
        listener.onSkillActivate(click(Action.RIGHT_CLICK_AIR));

        hold(Material.IRON_SWORD, "standard_sword");
        when(build.getActiveSkills()).thenReturn(List.of());
        listener.onSkillActivate(click(Action.RIGHT_CLICK_AIR));

        when(roles.getRole(player)).thenReturn(Optional.empty());
        listener.onSkillActivate(click(Action.RIGHT_CLICK_AIR));

        assertTrue(used.isEmpty());
    }

    @Test
    @DisplayName("right clicking a door opens it without using a skill, and holds skills back briefly")
    void doorsKeepTheirClick() {
        final Block door = block(Material.OAK_DOOR, 64);
        final PlayerInteractEvent event = clickBlock(door);

        listener.onRightClickCancellations(event);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        verify(cooldowns).use(player, "DoorAccess", 0.01, false);

        equip(interactSkill(SkillType.SWORD, Action.RIGHT_CLICK_BLOCK), 1);
        hold(Material.IRON_SWORD, "standard_sword");
        when(cooldowns.hasCooldown(player, "DoorAccess")).thenReturn(true);
        listener.onSkillActivate(clickBlock(block(Material.STONE, 64)));
        assertTrue(used.isEmpty());
    }

    @Test
    @DisplayName("right clicking a sponge underfoot keeps the item from being used, one overhead doesn't")
    void spongesUnderfootBlockTheItem() {
        player.setLocation(new Location(player.getWorld(), 0, 65, 0));

        final PlayerInteractEvent below = clickBlock(block(Material.SPONGE, 64));
        listener.onRightClickCancellations(below);
        final PlayerInteractEvent above = clickBlock(block(Material.SPONGE, 67));
        listener.onRightClickCancellations(above);

        assertEquals(Event.Result.DENY, below.useItemInHand());
        assertFalse(above.useItemInHand() == Event.Result.DENY);
        verify(cooldowns, never()).use(any(), anyString(), Mockito.anyDouble(), Mockito.anyBoolean());
    }

    @Test
    @DisplayName("dropping a sword toggles each toggle skill in the build and keeps the sword")
    void droppingASwordToggles() {
        final Skill toggle = mock(Skill.class, withSettings().extraInterfaces(ToggleSkill.class));
        when(toggle.getType()).thenReturn(SkillType.PASSIVE_B);
        equip(toggle, 2);
        equip(interactSkill(SkillType.SWORD, Action.RIGHT_CLICK_AIR), 1);

        final PlayerDropItemEvent drop = drop(Material.IRON_SWORD, "standard_sword");
        listener.onDrop(drop);

        assertTrue(drop.isCancelled());
        assertEquals(1, used.size());
        assertTrue(used.getFirst() instanceof PlayerUseToggleSkillEvent);
        assertSame(toggle, used.getFirst().getSkill());
        assertEquals(2, used.getFirst().getLevel());
    }

    @Test
    @DisplayName("a drop from the inventory screen toggles nothing")
    void inventoryDropsDontToggle() {
        final Skill toggle = mock(Skill.class, withSettings().extraInterfaces(ToggleSkill.class));
        when(toggle.getType()).thenReturn(SkillType.PASSIVE_B);
        equip(toggle, 2);
        final InventoryClickEvent inventoryDrop = new InventoryClickEvent(player.openInventory(player.getInventory()),
                InventoryType.SlotType.CONTAINER, 0, ClickType.DROP, InventoryAction.DROP_ONE_SLOT);
        listener.onInventoryDrop(inventoryDrop);

        final PlayerDropItemEvent drop = drop(Material.IRON_SWORD, "standard_sword");
        listener.onDrop(drop);

        assertFalse(drop.isCancelled());
        assertTrue(used.isEmpty());

        // Only that one drop is let through
        final PlayerDropItemEvent next = drop(Material.IRON_SWORD, "standard_sword");
        listener.onDrop(next);
        assertTrue(next.isCancelled());
    }

    private static Skill interactSkill(SkillType type, Action... actions) {
        final Skill skill = mock(Skill.class, withSettings().extraInterfaces(InteractSkill.class));
        when(skill.getType()).thenReturn(type);
        when(((InteractSkill) skill).getActions()).thenReturn(actions);
        return skill;
    }

    private void equip(Skill skill, int level) {
        final BuildSkill buildSkill = new BuildSkill(skill, level);
        activeSkills.add(buildSkill);
        when(build.getBuildSkill(skill.getType())).thenReturn(buildSkill);
    }

    private void hold(Material material, String key) {
        player.getInventory().setItemInMainHand(weapon(material, key));
    }

    private static ItemStack weapon(Material material, String key) {
        final ItemStack item = new ItemStack(material);
        item.editPersistentDataContainer(pdc -> pdc.set(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING,
                "core:" + key));
        return item;
    }

    private PlayerInteractEvent click(Action action) {
        return new PlayerInteractEvent(player, action, player.getInventory().getItemInMainHand(), null, BlockFace.UP,
                EquipmentSlot.HAND);
    }

    private PlayerInteractEvent clickBlock(Block block) {
        return new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, player.getInventory().getItemInMainHand(),
                block, BlockFace.UP, EquipmentSlot.HAND);
    }

    private Block block(Material type, int y) {
        final Block block = player.getWorld().getBlockAt(0, y, 0);
        block.setType(type);
        return block;
    }

    private PlayerDropItemEvent drop(Material material, String key) {
        final Item item = mock(Item.class);
        when(item.getItemStack()).thenReturn(weapon(material, key));
        return new PlayerDropItemEvent(player, item);
    }
}
