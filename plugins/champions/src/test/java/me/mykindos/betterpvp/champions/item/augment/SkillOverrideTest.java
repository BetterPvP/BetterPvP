package me.mykindos.betterpvp.champions.item.augment;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChains;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.AssassinAxeInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.BlinkInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.LeapInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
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
import org.mockito.ArgumentCaptor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The behaviour override framework (CLANS-219), end to end on the ported Assassin axe skills: a crystal socketed in
 * the held axe swaps that player's node for the skill, and only theirs, through the real {@link AugmentResolver},
 * {@link AugmentSkillOverrides} and {@link SkillChainProvider}. One example is skill-specific (Shadowstep rewrites
 * Blink), one generic (a test augment that wraps every movement skill).
 */
@DisplayName("Behaviour overrides from augments")
class SkillOverrideTest {

    /** The augmented axe, a plain axe, and a sword; all are skill weapons. */
    private static final Material AUGMENTED_AXE = Material.IRON_AXE;
    private static final Material PLAIN_AXE = Material.STONE_AXE;
    private static final Map<Material, SkillType> WEAPONS = Map.of(AUGMENTED_AXE, SkillType.AXE,
            PLAIN_AXE, SkillType.AXE, Material.IRON_SWORD, SkillType.SWORD);

    /** A generic override for this test: wraps every movement skill. */
    private static final SkillAugment AFTERIMAGE = SkillAugment.builder(AugmentId.of("afterimage"), "Afterimage",
                    AugmentKind.GENERIC_OVERRIDE, ItemRarity.RARE, 2)
            .target(AugmentTarget.ACTIVE).requires(SkillTag.MOVEMENT)
            .rewrites((skill, own) -> own instanceof SkillInteraction<?>).rerollWeight(1).build();

    private final Map<String, SkillAugment> catalogue = new HashMap<>();
    private final Map<String, SkillAugmentTier> tiers = new HashMap<>();
    private final Map<Material, List<Socketable>> sockets = new EnumMap<>(Material.class);
    private final Map<Player, Map<SkillType, Skill>> builds = new HashMap<>();
    private final AtomicInteger tick = new AtomicInteger();

    private final BuildManager buildManager = mock(BuildManager.class);
    private final RoleManager roleManager = mock(RoleManager.class);
    private final ActiveInteractionTracker tracker = mock(ActiveInteractionTracker.class);
    private final SkillLevelService levels = mock(SkillLevelService.class);
    private final SkillCosts costs = mock(SkillCosts.class);

    private final Blink blink = skill(Blink.class, "Blink");
    private final Leap leap = skill(Leap.class, "Leap");
    private BlinkInteraction blinkInteraction;
    private LeapInteraction leapInteraction;
    private Shadowstep shadowstep;
    private final List<Afterimage<?>> afterimages = new ArrayList<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private AugmentResolver resolver;
    private SkillChainProvider chains;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer();
        bob = server.addPlayer();
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
        catalogue.put(AFTERIMAGE.getId(), AFTERIMAGE);

        blinkInteraction = AssassinAxeInteractions.blink(blink, levels, costs);
        leapInteraction = AssassinAxeInteractions.leap(leap, levels, costs);
        shadowstep = new Shadowstep(blink, levels, costs);

        resolver = new AugmentResolver(item -> WEAPONS.get(item.getType()),
                item -> sockets.getOrDefault(item.getType(), List.of()),
                (player, skill) -> builds.getOrDefault(player, Map.of()).containsValue(skill),
                tick::get);
        final AugmentSkillOverrides overrides = new AugmentSkillOverrides(resolver::getAugments,
                OwnBindings.of(() -> List.of(blinkInteraction, leapInteraction)), List.of(
                SkillOverride.ofSkill(AssassinAugments.SHADOWSTEP, blink, tier -> shadowstep),
                SkillOverride.wrapping(AFTERIMAGE.getAugmentId(), (base, tier) -> afterimage(base, tier.getTier()))));
        chains = SkillChains.provider(buildManager, roleManager, tracker, Set.of(blinkInteraction, leapInteraction),
                Set.of(overrides), Set.of(resolver), item -> WEAPONS.get(item.getType()));

        when(roleManager.getRole(any())).thenReturn(Optional.of(Role.ASSASSIN));
        when(buildManager.getObject(any(String.class))).thenAnswer(call -> builds.keySet().stream()
                .filter(player -> player.getUniqueId().toString().equals(call.getArgument(0)))
                .findFirst()
                .map(this::gamerBuilds));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("skill-specific: Shadowstep in Alice's axe replaces Blink for her alone, and no Blink node is left in her chains")
    void skillSpecificOverrideIsPerPlayer() {
        equip(alice, blink);
        equip(bob, blink);
        sockets.put(AUGMENTED_AXE, List.of(tier("shadowstep", 1)));
        hold(alice, AUGMENTED_AXE);
        hold(bob, PLAIN_AXE);

        final List<InteractionChain> alices = chains.getChains(alice, alice.getInventory().getItemInMainHand());
        final List<InteractionChain> bobs = chains.getChains(bob, bob.getInventory().getItemInMainHand());

        assertSame(shadowstep, root(alices));
        assertTrue(interactions(alices).stream().noneMatch(SkillOverrideTest::isBlinks),
                "neither Blink's click nor its suffocation handler can reach Alice");
        assertSame(blinkInteraction, root(bobs), "Bob, on the same Blink singleton, keeps the base behaviour");
        assertTrue(interactions(bobs).stream().anyMatch(interaction -> interaction != blinkInteraction
                && isBlinks(interaction)), "Bob keeps Blink's background suffocation handler");
    }

    @Test
    @DisplayName("skill-specific: the same crystal in Bob's hand changes Bob, while Alice with a plain axe is unchanged")
    void followsTheItemNotThePlayer() {
        equip(alice, blink);
        equip(bob, blink);
        sockets.put(AUGMENTED_AXE, List.of(tier("shadowstep", 1)));
        hold(alice, PLAIN_AXE);
        hold(bob, AUGMENTED_AXE);

        assertSame(blinkInteraction, root(chains.getChains(alice, new ItemStack(PLAIN_AXE))));
        assertSame(shadowstep, root(chains.getChains(bob, new ItemStack(AUGMENTED_AXE))));
    }

    @Test
    @DisplayName("generic: a tag override wraps each skill it targets for its holder, on top of that skill's own behaviour")
    void genericOverrideWrapsTheBase() {
        equip(alice, leap);
        equip(bob, leap);
        sockets.put(AUGMENTED_AXE, List.of(tier("afterimage", 2)));
        hold(alice, AUGMENTED_AXE);
        hold(bob, PLAIN_AXE);

        final Afterimage<?> alices = assertInstanceOf(Afterimage.class,
                root(chains.getChains(alice, new ItemStack(AUGMENTED_AXE))));
        assertSame(leapInteraction, alices.getBase(), "it wraps Leap's own behaviour");
        assertEquals(2, alices.tier);
        assertSame(leapInteraction, root(chains.getChains(bob, new ItemStack(PLAIN_AXE))));

        // The same crystal over Blink wraps Blink instead, background included
        equip(alice, blink);
        changed(alice);
        final List<InteractionChain> withBlink = chains.getChains(alice, new ItemStack(AUGMENTED_AXE));
        final Afterimage<?> overBlink = assertInstanceOf(Afterimage.class, root(withBlink));
        assertSame(blinkInteraction, overBlink.getBase());
        assertEquals(blinkInteraction.getBackground(), overBlink.getBackground());
    }

    @Test
    @DisplayName("swapping weapons mid-use cancels what ran on the side left, both ways, and Bob is never touched")
    void weaponSwapCleansUpBothSides() {
        equip(alice, blink);
        equip(bob, blink);
        sockets.put(AUGMENTED_AXE, List.of(tier("shadowstep", 1)));
        hold(alice, AUGMENTED_AXE);
        hold(bob, PLAIN_AXE);
        final InteractionChain bobs = chains.getChains(bob, new ItemStack(PLAIN_AXE)).getFirst();
        final InteractionChain overridden = chains.getChains(alice, new ItemStack(AUGMENTED_AXE)).getFirst();

        hold(alice, PLAIN_AXE);
        final InteractionChain base = chains.getChains(alice, new ItemStack(PLAIN_AXE)).getFirst();
        assertSame(blinkInteraction, base.getRoots().getFirst().getInteraction());
        verify(tracker).cancelChain(alice.getUniqueId(), overridden);

        hold(alice, AUGMENTED_AXE);
        final InteractionChain again = chains.getChains(alice, new ItemStack(AUGMENTED_AXE)).getFirst();
        assertNotSame(overridden, again, "a fresh chain, with nothing left over from before");
        assertSame(shadowstep, again.getRoots().getFirst().getInteraction(), "the same replacement is reused");
        verify(tracker).cancelChain(alice.getUniqueId(), base);

        assertSame(bobs, chains.getChains(bob, new ItemStack(PLAIN_AXE)).getFirst());
        verify(tracker, never()).cancelChain(eq(bob.getUniqueId()), any());
    }

    @Test
    @DisplayName("swapping back and forth cancels every chain left behind, background ones included, exactly once")
    void eachSwapCleansUpExactlyOnce() {
        equip(alice, blink);
        sockets.put(AUGMENTED_AXE, List.of(tier("shadowstep", 1)));

        final List<List<InteractionChain>> held = new ArrayList<>();
        for (Material material : List.of(AUGMENTED_AXE, PLAIN_AXE, AUGMENTED_AXE, PLAIN_AXE)) {
            hold(alice, material);
            final List<InteractionChain> side = chains.getChains(alice, new ItemStack(material));
            // Reading again, and an unrelated change, start and stop nothing
            assertSameChains(side, chains.getChains(alice, new ItemStack(material)));
            changed(alice);
            assertSameChains(side, chains.getChains(alice, new ItemStack(material)));
            final boolean overridden = material == AUGMENTED_AXE;
            assertEquals(overridden, root(side) == shadowstep, material + " roots the right behaviour");
            assertEquals(!overridden, interactions(side).stream().anyMatch(SkillOverrideTest::isBlinks),
                    "Blink's own nodes, its background handler included, are there only without the override");
            held.add(side);
        }

        final ArgumentCaptor<InteractionChain> cancelled = ArgumentCaptor.forClass(InteractionChain.class);
        verify(tracker, atLeast(0)).cancelChain(eq(alice.getUniqueId()), cancelled.capture());
        final List<InteractionChain> left = held.subList(0, 3).stream().flatMap(List::stream).toList();
        assertEquals(left.size(), cancelled.getAllValues().size(), "one cancel per chain left behind");
        for (InteractionChain chain : left) {
            assertEquals(1, cancelled.getAllValues().stream().filter(c -> c == chain).count(),
                    "cancelled exactly once: " + root(List.of(chain)));
        }
        for (InteractionChain chain : held.getLast()) {
            assertTrue(cancelled.getAllValues().stream().noneMatch(c -> c == chain), "the chains in hand keep running");
        }
    }

    private static void assertSameChains(List<InteractionChain> expected, List<InteractionChain> actual) {
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            assertSame(expected.get(i), actual.get(i));
        }
    }

    @Test
    @DisplayName("an unchanged override keeps the player's chain, so nothing running in it is cut short")
    void unchangedOverrideKeepsTheChain() {
        equip(alice, blink);
        sockets.put(AUGMENTED_AXE, List.of(tier("shadowstep", 1)));
        hold(alice, AUGMENTED_AXE);
        final InteractionChain first = chains.getChains(alice, new ItemStack(AUGMENTED_AXE)).getFirst();

        changed(alice);
        changed(alice);

        assertSame(first, chains.getChains(alice, new ItemStack(AUGMENTED_AXE)).getFirst());
        verify(tracker, never()).cancelChain(any(), any());
    }

    @Test
    @DisplayName("an override crystal on a weapon of another type, or for a skill not equipped, changes nothing")
    void onlyWhereTheSkillReadsIt() {
        equip(alice, leap);
        sockets.put(Material.IRON_SWORD, List.of(tier("afterimage", 1)));
        sockets.put(AUGMENTED_AXE, List.of(tier("shadowstep", 1)));

        hold(alice, Material.IRON_SWORD);
        assertTrue(chains.getChains(alice, new ItemStack(Material.IRON_SWORD)).isEmpty(), "Leap is no sword skill");
        hold(alice, AUGMENTED_AXE);
        assertSame(leapInteraction, root(chains.getChains(alice, new ItemStack(AUGMENTED_AXE))),
                "Shadowstep rewrites Blink only, and the sword's crystal doesn't count for an axe skill");
    }

    // MARK: Picking one override

    @Test
    @DisplayName("skill-specific beats generic, then higher rarity, then the order found; one without an implementation doesn't count")
    void precedence() {
        final Skill backstab = mock(Backstab.class);
        when(backstab.getName()).thenReturn("Backstab");
        final SkillAugment genericPassive = SkillAugment.builder(AugmentId.of("test-generic"), "Test generic",
                AugmentKind.GENERIC_OVERRIDE, ItemRarity.UNCOMMON, 3).target(AugmentTarget.PASSIVE).build();
        final SkillAugment other = SkillAugment.builder(AugmentId.of("test-other"), "Test other",
                AugmentKind.GENERIC_OVERRIDE, ItemRarity.UNCOMMON, 1).target(AugmentTarget.PASSIVE).build();
        final SkillAugment unimplemented = SkillAugment.builder(AugmentId.of("test-unimplemented"),
                "Test unimplemented",
                AugmentKind.SKILL_OVERRIDE, ItemRarity.LEGENDARY, 1).skill(Role.ASSASSIN, Backstab.class,
                        SkillType.PASSIVE_B)
                .build();
        catalogue.put("test-generic", genericPassive);
        catalogue.put("test-other", other);
        catalogue.put("test-unimplemented", unimplemented);
        final SkillInteraction<?> base = new Shadowstep(backstab, levels, costs);
        final Deque<List<SkillAugmentTier>> worn = new ArrayDeque<>();
        final Map<String, SkillInteraction<?>> replacements = new HashMap<>();
        final List<SkillOverride> implementations = new ArrayList<>();
        for (String id : List.of("ambush", "test-generic", "test-other")) {
            implementations.add(SkillOverride.of(AugmentId.of(id), (own,
                    tier) -> replacements.computeIfAbsent(
                    id + tier.getTier(), key -> new Shadowstep(backstab, levels, costs))));
        }
        final AugmentSkillOverrides overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(worn.peek()), OwnBindings.of(() -> List.of(base)),
                implementations);

        // Helmet: generic tier 1 (Uncommon); boots: Ambush I (Epic). Skill-specific wins though found later
        worn.push(List.of(tier("test-generic", 1), tier("ambush", 1)));
        final Interaction picked = pick(overrides, backstab, base);
        assertSame(replacements.get("ambush1"), picked);
        assertEquals("ambush", overrides.getWinner(alice, backstab).orElseThrow().augment().getId());

        // Two generics: the rarer one (tier 3, Epic) wins over one found first
        worn.push(List.of(tier("test-generic", 1), tier("test-generic", 3)));
        final Interaction rarer = pick(overrides, backstab, base);
        assertSame(replacements.get("test-generic3"), rarer);

        // Same rarity: the one found first wins
        worn.push(List.of(tier("test-other", 1), tier("test-generic", 1)));
        final Interaction first = pick(overrides, backstab, base);
        assertSame(replacements.get("test-other1"), first);

        // A Legendary override nobody implemented yet doesn't block the one that is
        final SkillAugmentTier notImplemented = new SkillAugmentTier(unimplemented, 1, mock(AugmentItemTypes.class),
                AugmentUsability.ANYWHERE, () -> AugmentState.defaults(unimplemented).withImplemented(false));
        worn.push(List.of(notImplemented, tier("test-other", 1)));
        final Interaction implemented = pick(overrides, backstab, base);
        assertSame(replacements.get("test-other1"), implemented);
        assertEquals("test-other", overrides.getWinner(alice, backstab).orElseThrow().augment().getId());

        // Nothing applies: the skill keeps its own behaviour
        worn.push(List.of(tier("swiftness", 1)));
        assertNull(pick(overrides, backstab, base));
        assertTrue(overrides.getWinner(alice, backstab).isEmpty());
    }

    @Test
    @DisplayName("a replacement must be for the skill it replaces")
    void replacementMustBeForTheSameSkill() {
        final AugmentSkillOverrides overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(List.of(tier("shadowstep", 1))),
                OwnBindings.of(() -> List.of(blinkInteraction)),
                List.of(SkillOverride.of(AssassinAugments.SHADOWSTEP, (own, tier) -> leapInteraction)));

        assertThrows(IllegalStateException.class,
                () -> overrides.override(alice, blink, SkillType.AXE, blinkInteraction));
    }

    @Test
    @DisplayName("a behaviour must replace every skill its augment says it rewrites, as its numbers already apply")
    void behaviourMustReplaceWhatItsAugmentRewrites() {
        final AugmentSkillOverrides overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(List.of(tier("shadowstep", 1))),
                OwnBindings.of(() -> List.of(blinkInteraction)),
                List.of(SkillOverride.of(AssassinAugments.SHADOWSTEP, (own, tier) -> null)));

        assertTrue(overrides.getWinner(alice, blink).isPresent());
        assertThrows(IllegalStateException.class,
                () -> overrides.override(alice, blink, SkillType.AXE, blinkInteraction));
    }

    @Test
    @DisplayName("only one behaviour can be bound for an augment")
    void oneBehaviourPerAugment() {
        assertThrows(IllegalStateException.class, () -> new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(List.of()),
                OwnBindings.of(() -> List.of(blinkInteraction)),
                List.of(SkillOverride.of(AssassinAugments.SHADOWSTEP, (own, tier) -> own),
                        SkillOverride.of(AssassinAugments.SHADOWSTEP, (own, tier) -> own))));
    }

    // MARK: Helpers

    private static Interaction pick(AugmentSkillOverrides overrides, Skill skill, SkillInteraction<?> base) {
        final var binding = overrides.override(mock(Player.class), skill, SkillType.PASSIVE_B, base);
        return binding == null ? null : binding.getInteraction();
    }

    private void equip(Player player, Skill axeSkill) {
        builds.put(player, new EnumMap<>(Map.of(SkillType.AXE, axeSkill)));
    }

    private void hold(PlayerMock player, Material material) {
        player.getInventory().setItemInMainHand(new ItemStack(material));
        changed(player);
    }

    /** What a held item, armour or socket change does: invalidate the player, in a later tick. */
    private void changed(Player player) {
        tick.incrementAndGet();
        final EntityEquipmentChangedEvent event = mock(EntityEquipmentChangedEvent.class);
        when(event.getEntity()).thenReturn(player);
        chains.onEquipmentChange(event);
        tick.incrementAndGet();
    }

    private SkillAugmentTier tier(String id, int tier) {
        return tiers.computeIfAbsent(id + "_" + tier,
                key -> new SkillAugmentTier(catalogue.get(id), tier, mock(AugmentItemTypes.class)));
    }

    private GamerBuilds gamerBuilds(Player player) {
        final GamerBuilds gamerBuilds = mock(GamerBuilds.class);
        final RoleBuild build = mock(RoleBuild.class);
        when(gamerBuilds.getActiveBuild(any())).thenReturn(build);
        when(build.getBuildSkill(any())).thenAnswer(call -> {
            final Skill skill = builds.get(player).get((SkillType) call.getArgument(0));
            return skill == null ? null : new BuildSkill(skill, 3);
        });
        return gamerBuilds;
    }

    private static Interaction root(List<InteractionChain> chains) {
        return chains.getFirst().getRoots().getFirst().getInteraction();
    }

    private static List<Interaction> interactions(List<InteractionChain> chains) {
        final List<Interaction> all = new ArrayList<>();
        final Deque<InteractionChainNode> nodes = new ArrayDeque<>();
        chains.forEach(chain -> nodes.addAll(chain.getRoots()));
        while (!nodes.isEmpty()) {
            final InteractionChainNode node = nodes.pop();
            all.add(node.getInteraction());
            nodes.addAll(node.getChildren());
        }
        return all;
    }

    /** Blink's own behaviour: its interaction or one of its inner background interactions. */
    private static boolean isBlinks(Interaction interaction) {
        return interaction instanceof BlinkInteraction || interaction.getClass().getEnclosingClass() == BlinkInteraction.class;
    }

    private <S extends Skill> Afterimage<S> afterimage(SkillInteraction<S> base, int tier) {
        final Afterimage<S> wrapper = new Afterimage<>(base, tier);
        afterimages.add(wrapper);
        return wrapper;
    }

    private static <S extends Skill> S skill(Class<S> type, String name) {
        final S skill = mock(type);
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(SkillType.AXE);
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        final Set<SkillTag> tags = new HashSet<>(Set.of(SkillTag.MOVEMENT));
        when(skill.getSkillTags()).thenReturn(tags);
        when(skill.hasSkillTag(any())).thenAnswer(call -> tags.contains(call.<SkillTag>getArgument(0)));
        return skill;
    }

    /** Stands in for a skill-specific rewrite: a whole new behaviour for the skill. */
    private static final class Shadowstep extends SkillInteraction<Skill> {

        private Shadowstep(Skill skill, SkillLevelService levels, SkillCosts costs) {
            super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** Stands in for a generic override: the skill's own behaviour, wrapped. */
    private static final class Afterimage<S extends Skill> extends WrappingSkillInteraction<S> {

        private final int tier;

        private Afterimage(SkillInteraction<S> base, int tier) {
            super(base);
            this.tier = tier;
        }
    }
}
