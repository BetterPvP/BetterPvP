package me.mykindos.betterpvp.champions.champions.skills.interaction;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.ApplyBuildEvent;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeEvent;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.timing.InputCount;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.entity.ZombieMock;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Champions' per-player skill chains (CLANS-226): one per slot from the player's build, the held weapon's slot plus
 * both passives, kept while unchanged and rebuilt when the build, role, equipment or an override changes.
 */
@DisplayName("Skill chains from a player's build")
class SkillChainProviderTest {

    private final BuildManager buildManager = mock(BuildManager.class);
    private final RoleManager roleManager = mock(RoleManager.class);
    private final ActiveInteractionTracker tracker = mock(ActiveInteractionTracker.class);
    private final Map<Player, Map<SkillType, Skill>> builds = new HashMap<>();
    private final Map<Player, Role> roles = new HashMap<>();
    private final AtomicReference<SkillInteractionBinding> override = new AtomicReference<>();

    private final Skill leap = skill("Leap");
    private final Skill blink = skill("Blink");
    private final Skill lazer = skill("Static Lazer");
    private final Skill barbs = skill("Barbed Arrows");
    private final Skill smoke = skill("Smoke Bomb");
    private final Skill notPorted = skill("Not ported");
    private final Binding leapBinding = new Binding(leap, InteractionInputs.RIGHT_CLICK);
    private final Binding blinkBinding = new Binding(blink, InteractionInputs.RIGHT_CLICK);
    private final Binding lazerBinding = new Binding(lazer, InteractionInputs.RIGHT_CLICK);
    private final Binding barbsBinding = new Binding(barbs, InteractionInputs.DAMAGE_DEALT);
    private final Binding smokeBinding = new Binding(smoke, InteractionInputs.DAMAGE_TAKEN);

    private ItemStack sword;
    private ItemStack axe;
    private ItemStack bow;
    private ItemStack stick;

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private SkillChainProvider provider;
    /** The players the provider told its listener about. */
    private final List<UUID> heard = new ArrayList<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer();
        bob = server.addPlayer();
        sword = new ItemStack(Material.IRON_SWORD);
        axe = new ItemStack(Material.IRON_AXE);
        bow = new ItemStack(Material.BOW);
        stick = new ItemStack(Material.STICK);

        final Map<Material, SkillType> slots = Map.of(Material.IRON_SWORD, SkillType.SWORD, Material.IRON_AXE, SkillType.AXE,
                Material.BOW, SkillType.BOW);
        provider = new SkillChainProvider(buildManager, roleManager, tracker,
                Set.of(leapBinding, blinkBinding, lazerBinding, barbsBinding, smokeBinding),
                Set.of((player, skill, slot, base) -> skill == leap ? override.get() : null), Set.of(heard::add),
                item -> slots.get(item.getType()));

        when(roleManager.getRole(any())).thenAnswer(call -> Optional.ofNullable(roles.get(call.getArgument(0))));
        when(buildManager.getObject(any(String.class))).thenAnswer(call -> {
            final String id = call.getArgument(0);
            return builds.keySet().stream()
                    .filter(player -> player.getUniqueId().toString().equals(id))
                    .findFirst()
                    .map(this::gamerBuilds);
        });

        equip(alice, Role.ASSASSIN, Map.of(SkillType.SWORD, lazer, SkillType.AXE, leap, SkillType.BOW, notPorted,
                SkillType.PASSIVE_A, smoke, SkillType.PASSIVE_B, barbs));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an input gets the held weapon's slot chain and both passive chains, and passives whatever is held")
    void slotChainPlusPassives() {
        final List<InteractionChain> withSword = provider.getChains(alice, sword);
        final List<InteractionChain> withAxe = provider.getChains(alice, axe);
        final List<InteractionChain> withStick = provider.getChains(alice, stick);
        final List<InteractionChain> emptyHanded = provider.getChains(alice, null);

        assertEquals(3, withSword.size());
        assertEquals(lazer.getName(), rootName(withSword.getFirst()));
        assertEquals(leap.getName(), rootName(withAxe.getFirst()));
        assertNotSame(withSword.getFirst(), withAxe.getFirst(), "each slot has its own chain");
        assertEquals(withSword.subList(1, 3), withAxe.subList(1, 3));
        assertEquals(List.of(smoke.getName(), barbs.getName()), withStick.stream().map(this::rootName).toList());
        assertEquals(withStick, emptyHanded);
    }

    @Test
    @DisplayName("a skill without a bound interaction gets no chain, so its legacy handlers stay in charge")
    void onlyPortedSkills() {
        assertEquals(2, provider.getChains(alice, bow).size(), "only the passives: the bow skill isn't ported");
        assertTrue(new SkillChainProvider(buildManager, roleManager, tracker, Set.of(), Set.of(), Set.of(),
                item -> null)
                .getChains(alice, sword).isEmpty(), "nothing is ported yet");
    }

    @Test
    @DisplayName("a player's chains are theirs: another player has their own, and an entity none")
    void chainsArePerPlayer() {
        equip(bob, Role.ASSASSIN, Map.of(SkillType.SWORD, lazer));

        final InteractionChain alices = provider.getChains(alice, sword).getFirst();
        final InteractionChain bobs = provider.getChains(bob, sword).getFirst();

        assertNotSame(alices, bobs);
        assertEquals(lazer.getName(), rootName(bobs));
        assertEquals(1, provider.getChains(bob, sword).size(), "Bob has no passives");
        assertTrue(provider.getChains(new ZombieMock(server, UUID.randomUUID()), sword).isEmpty());
    }

    @Test
    @DisplayName("chains are the same instances on every input while nothing changes, even across invalidations")
    void stableInstances() {
        final List<InteractionChain> first = provider.getChains(alice, sword);
        provider.getChains(alice, sword);
        provider.invalidate(alice);
        final List<InteractionChain> after = provider.getChains(alice, sword);

        for (int i = 0; i < first.size(); i++) {
            assertSame(first.get(i), after.get(i));
        }
        verify(tracker, never()).cancelChain(any(), any());
    }

    @Test
    @DisplayName("a build change rebuilds only the slot that changed and cancels what ran in the old chain")
    void buildChange() {
        final InteractionChain oldAxe = provider.getChains(alice, axe).getFirst();
        final InteractionChain sword1 = provider.getChains(alice, sword).getFirst();

        builds.get(alice).put(SkillType.AXE, blink);
        final ApplyBuildEvent apply = mock(ApplyBuildEvent.class);
        when(apply.getPlayer()).thenReturn(alice);
        provider.onApplyBuild(apply);
        final InteractionChain newAxe = provider.getChains(alice, axe).getFirst();

        assertEquals(blink.getName(), rootName(newAxe));
        assertNotSame(oldAxe, newAxe);
        assertSame(sword1, provider.getChains(alice, sword).getFirst());
        verify(tracker).cancelChain(alice.getUniqueId(), oldAxe);
    }

    @Test
    @DisplayName("a role change rebuilds from the new role's build, and a slot left empty is cleared")
    void roleChange() {
        final InteractionChain oldSword = provider.getChains(alice, sword).getFirst();
        final InteractionChain oldAxe = provider.getChains(alice, axe).getFirst();

        equip(alice, Role.MAGE, Map.of(SkillType.SWORD, blink));
        final RoleChangeEvent change = mock(RoleChangeEvent.class);
        when(change.getLivingEntity()).thenReturn(alice);
        provider.onRoleChange(change);

        assertEquals(blink.getName(), rootName(provider.getChains(alice, sword).getFirst()));
        assertTrue(provider.getChains(alice, axe).isEmpty());
        verify(tracker).cancelChain(alice.getUniqueId(), oldSword);
        verify(tracker).cancelChain(alice.getUniqueId(), oldAxe);
    }

    @Test
    @DisplayName("an override swaps that player's node when their equipment changes, and swapping back rebuilds again")
    void overrideSwapsTheNode() {
        final InteractionChain base = provider.getChains(alice, axe).getFirst();
        final Binding recoil = new Binding(leap, InteractionInputs.RIGHT_CLICK);

        override.set(recoil);
        provider.onEquipmentChange(equipmentChange(alice));
        final InteractionChain overridden = provider.getChains(alice, axe).getFirst();

        assertNotSame(base, overridden);
        assertSame(recoil.getInteraction(), overridden.getRoots().getFirst().getInteraction());
        verify(tracker).cancelChain(alice.getUniqueId(), base);

        provider.onEquipmentChange(equipmentChange(alice));
        assertSame(overridden, provider.getChains(alice, axe).getFirst(), "the same override keeps its chain");

        override.set(null);
        provider.onEquipmentChange(equipmentChange(alice));
        final InteractionChain restored = provider.getChains(alice, axe).getFirst();
        assertSame(leapBinding.getInteraction(), restored.getRoots().getFirst().getInteraction());
        verify(tracker).cancelChain(alice.getUniqueId(), overridden);
    }

    @Test
    @DisplayName("a changed loadout is retired on the next tick even if the player sends no input")
    void retiredWithoutInput() {
        final InteractionChain oldAxe = provider.getChains(alice, axe).getFirst();

        builds.get(alice).put(SkillType.AXE, blink);
        provider.invalidate(alice);
        provider.retireStaleChains();

        verify(tracker).cancelChain(alice.getUniqueId(), oldAxe);
    }

    @Test
    @DisplayName("a player who leaves is forgotten, and gets new chains when they are back")
    void forget() {
        final InteractionChain before = provider.getChains(alice, sword).getFirst();

        provider.forget(alice.getUniqueId());

        assertNotSame(before, provider.getChains(alice, sword).getFirst());
        verify(tracker, never()).cancelChain(any(), any());
    }

    @Test
    @DisplayName("chain listeners hear every trigger that invalidates a loadout, and a player who leaves")
    void invalidationListeners() {
        final ApplyBuildEvent applyBuild = mock(ApplyBuildEvent.class);
        when(applyBuild.getPlayer()).thenReturn(alice);
        final RoleChangeEvent roleChange = mock(RoleChangeEvent.class);
        when(roleChange.getLivingEntity()).thenReturn(bob);

        provider.onApplyBuild(applyBuild);
        provider.onEquipmentChange(equipmentChange(alice));
        provider.onRoleChange(roleChange);
        provider.forget(bob.getUniqueId());

        assertEquals(List.of(alice.getUniqueId(), alice.getUniqueId(), bob.getUniqueId(), bob.getUniqueId()), heard);
    }

    @Test
    @DisplayName("a skill can only be bound once")
    void oneBindingPerSkill() {
        assertThrows(IllegalStateException.class, () -> new SkillChainProvider(buildManager, roleManager, tracker,
                Set.of(leapBinding, new Binding(leap, InteractionInputs.LEFT_CLICK)), Set.of(), Set.of(),
                item -> null));
    }

    @Test
    @DisplayName("a weapon skill's background roots run whatever is held, beside the passives")
    void weaponBackgroundChainIsAlwaysOffered() {
        final Skill flash = skill("Flash");
        final Binding flashBinding = new Binding(flash, InteractionInputs.RIGHT_CLICK, InteractionInputs.TICK);
        provider = new SkillChainProvider(buildManager, roleManager, tracker, Set.of(flashBinding, smokeBinding),
                Set.of(), Set.of(), item -> item.getType() == Material.IRON_AXE ? SkillType.AXE : null);
        equip(bob, Role.ASSASSIN, Map.of(SkillType.AXE, flash, SkillType.PASSIVE_A, smoke));

        final List<InteractionChain> withAxe = provider.getChains(bob, axe);
        final List<InteractionChain> withStick = provider.getChains(bob, stick);

        assertEquals(3, withAxe.size(), "the axe chain, the passive and Flash's background chain");
        assertEquals(flash.getName(), rootName(withAxe.getFirst()));
        assertEquals(withAxe.subList(1, 3), withStick);
        assertEquals(InteractionInputs.TICK, withStick.get(1).getRoots().getFirst().getTriggerInput());
    }

    @Test
    @DisplayName("a background root must start on an input that allows several roots")
    void backgroundRootsNeedMultiRootInputs() {
        final Skill flash = skill("Flash");
        final Binding bad = new Binding(flash, InteractionInputs.RIGHT_CLICK, InteractionInputs.LEFT_CLICK);
        provider = new SkillChainProvider(buildManager, roleManager, tracker, Set.of(bad), Set.of(), Set.of(),
                item -> item.getType() == Material.IRON_AXE ? SkillType.AXE : null);
        equip(bob, Role.ASSASSIN, Map.of(SkillType.AXE, flash));

        assertThrows(IllegalStateException.class, () -> provider.getChains(bob, axe));
    }

    @Test
    @DisplayName("a prepared arrow's shot is a background root on the bow's shot, which only a bow sends")
    void bowShotBackgroundRoot() {
        final Skill silencing = skill("Silencing Arrow");
        final Binding arrow = new Binding(silencing, InteractionInputs.LEFT_CLICK, InteractionInputs.BOW_SHOOT);
        provider = new SkillChainProvider(buildManager, roleManager, tracker, Set.of(arrow), Set.of(), Set.of(),
                item -> item.getType() == Material.BOW ? SkillType.BOW : null);
        equip(bob, Role.ASSASSIN, Map.of(SkillType.BOW, silencing));

        final List<InteractionChain> withBow = provider.getChains(bob, bow);
        assertEquals(2, withBow.size(), "the bow chain and its background chain");
        assertTrue(withBow.get(1).binds(InteractionInputs.BOW_SHOOT));
        assertFalse(withBow.get(1).binds(InteractionInputs.LEFT_CLICK), "the click stays in the bow's own chain");
    }

    // MARK: Helpers

    private void equip(Player player, Role role, Map<SkillType, Skill> skills) {
        roles.put(player, role);
        builds.put(player, new EnumMap<>(skills));
    }

    private GamerBuilds gamerBuilds(Player player) {
        final GamerBuilds gamerBuilds = mock(GamerBuilds.class);
        final RoleBuild build = mock(RoleBuild.class);
        when(gamerBuilds.getActiveBuild(any())).thenAnswer(call -> call.getArgument(0) == roles.get(player) ? build : null);
        when(build.getBuildSkill(any())).thenAnswer(call -> {
            final Skill skill = builds.get(player).get((SkillType) call.getArgument(0));
            return skill == null ? null : new BuildSkill(skill, 3);
        });
        return gamerBuilds;
    }

    private String rootName(InteractionChain chain) {
        return chain.getRoots().getFirst().getInteraction().getName();
    }

    private static Skill skill(String name) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(name);
        return skill;
    }

    private static EntityEquipmentChangedEvent equipmentChange(Player player) {
        final EntityEquipmentChangedEvent event = mock(EntityEquipmentChangedEvent.class);
        when(event.getEntity()).thenReturn(player);
        return event;
    }

    /** A skill bound to an interaction named after it. */
    private static final class Binding implements SkillInteractionBinding {

        private final Skill skill;
        private final InteractionInput trigger;
        private final Interaction interaction;
        private final InteractionInput background;

        private Binding(Skill skill, InteractionInput trigger) {
            this(skill, trigger, null);
        }

        private Binding(Skill skill, InteractionInput trigger, InteractionInput background) {
            this.skill = skill;
            this.trigger = trigger;
            this.background = background;
            this.interaction = mock(Interaction.class);
            final String name = skill.getName();
            when(interaction.getName()).thenReturn(name);
        }

        @Override
        public @NotNull Skill getSkill() {
            return skill;
        }

        @Override
        public @NotNull InteractionInput getTrigger() {
            return trigger;
        }

        @Override
        public @NotNull Interaction getInteraction() {
            return interaction;
        }

        @Override
        public @NotNull List<InteractionChainNode> createBackgroundNodes() {
            return background == null ? List.of()
                    : List.of(new InteractionChainNode(background, interaction, Timing.ZERO, Timing.ZERO, InputCount.ONE));
        }
    }
}
