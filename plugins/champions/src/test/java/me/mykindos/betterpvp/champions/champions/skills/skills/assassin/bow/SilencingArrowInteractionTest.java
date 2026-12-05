package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow;

import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrow;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileOverride;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.TestProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.champions.combat.BowChargeTracker;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.champions.item.augment.AugmentContext;
import me.mykindos.betterpvp.champions.item.augment.AugmentItemTypes;
import me.mykindos.betterpvp.champions.item.augment.AugmentSkillOverrides;
import me.mykindos.betterpvp.champions.item.augment.OwnBindings;
import me.mykindos.betterpvp.champions.item.augment.SkillAugment;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentTier;
import me.mykindos.betterpvp.champions.item.augment.AugmentCatalogue;
import me.mykindos.betterpvp.champions.item.augment.override.Echoes;
import me.mykindos.betterpvp.champions.item.augment.override.GenericOverrides;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Silencing Arrow on the shared projectile path for prepared arrows (CLANS-218), with the real Multishot override:
 * Alice holds a bow with Multishot, Bob holds a plain one, and both play the same Silencing Arrow singleton.
 */
@DisplayName("Silencing Arrow on the prepared-arrow path")
class SilencingArrowInteractionTest {

    private final SilencingArrow skill = mock(SilencingArrow.class);
    private final SkillLevelService levels = InteractionRuns.levels(3);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final SkillProjectiles projectiles = mock(SkillProjectiles.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final List<PreparedArrow> tracked = new ArrayList<>();
    private final Map<UUID, List<SkillAugmentTier>> worn = new HashMap<>();

    private ServerMock server;
    private PlayerMock alice;
    private PlayerMock bob;
    private PlayerMock target;
    private PreparedArrows arrows;
    private SilencingArrowInteraction interaction;
    private AugmentSkillOverrides overrides;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        alice = server.addPlayer();
        bob = server.addPlayer();
        target = server.addPlayer();

        when(skill.getName()).thenReturn("Silencing Arrow");
        when(skill.getDisplayName()).thenReturn(Component.text("Silencing Arrow"));
        when(skill.getType()).thenReturn(SkillType.BOW);
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        when(skill.getDuration(anyInt())).thenReturn(1.5);
        when(skill.stat(any(), any(), anyDouble())).thenAnswer(call -> call.getArgument(2));
        when(costs.startCooldown(any(), any(), anyInt())).thenReturn(true);
        doAnswer(call -> tracked.add(call.getArgument(2))).when(projectiles).track(any(), any(), any());
        when(projectiles.of(any(), any())).thenAnswer(call -> List.copyOf(tracked));

        arrows = TestProjectiles.preparedArrows(projectiles, mock(DamageEventProcessor.class),
                mock(BowChargeTracker.class));
        interaction = new SilencingArrowInteraction(skill, levels, costs, arrows, effects);

        final Map<String, SkillAugment> catalogue = new HashMap<>();
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
        final Set<SkillInteraction<?>> interactions = Set.of(interaction);
        overrides = new AugmentSkillOverrides(
                (player, skill) -> AugmentContext.of(worn.getOrDefault(player.getUniqueId(), List.of())),
                OwnBindings.of(() -> List.copyOf(interactions)),
                List.of(GenericOverrides.multishot(SkillInteractions.of(interactions)),
                        GenericOverrides.pierce(SkillInteractions.of(interactions)),
                        GenericOverrides.chain(SkillInteractions.of(interactions)),
                        GenericOverrides.echo(SkillInteractions.of(interactions), new Echoes((task, ticks) -> { }))));
        worn.put(alice.getUniqueId(),
                List.of(new SkillAugmentTier(catalogue.get("multishot"), 1, mock(AugmentItemTypes.class))));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Multishot replaces Alice's Silencing Arrow, and leaves Bob's the skill's own")
    void onlyAliceIsOverridden() {
        assertInstanceOf(ProjectileOverride.class, override(alice));
        assertNull(override(bob), "Bob keeps Silencing Arrow's own behaviour");
    }

    @Test
    @DisplayName("without augments, the bow's own arrow carries the silence to the first target it hits, once")
    void plainShot() {
        prepare(bob);
        assertTrue(arrows.isPrepared(bob, skill));

        final Arrow shot = arrow(bob);
        shoot(bob, shot);
        assertFalse(arrows.isPrepared(bob, skill), "the shot spends the preparation");
        assertEquals(1, tracked.size(), "one arrow, the bow's own");
        assertSame(shot, tracked.getFirst().getArrow());
        assertEquals(ProjectileModifiers.SINGLE.count(), tracked.getFirst().getModifiers().count());
        verify(costs).startCooldown(bob, skill, 3);

        final DamageEvent hit = hit(bob, shot, target);
        verify(hit, never()).addModifier(any());
        verify(hit, never()).setCancelled(true);
        verify(effects).addEffect(target, EffectTypes.SILENCE, 1000L);
        assertTrue(tracked.getFirst().isSpent(), "the arrow carries the skill to one target");
    }

    @Test
    @DisplayName("Multishot fires 3 arrows at 70% damage that share their hits: a target is silenced once")
    void multishot() {
        prepare(alice);
        final Arrow shot = arrow(alice);
        shoot(alice, shot);

        assertEquals(3, tracked.size(), "the bow's arrow and two more");
        assertSame(shot, tracked.getFirst().getArrow(), "the bow's own arrow leads the volley");
        final Set<UUID> hits = tracked.getFirst().getModifiers().sharedHits();
        assertNotNull(hits, "the volley shares its hits");
        tracked.forEach(arrow -> assertSame(hits, arrow.getModifiers().sharedHits()));
        verify(costs, times(1)).startCooldown(alice, skill, 3);

        final DamageEvent first = hit(alice, tracked.get(0).getArrow(), target);
        final SkillDamageModifier.Multiplier multiplier = captureMultiplier(first);
        assertEquals(0.7, multiplier.getDamageOperand(), 1.0E-9);
        verify(effects, times(1)).addEffect(eq(target), eq(EffectTypes.SILENCE), anyLong());

        final DamageEvent second = hit(alice, tracked.get(1).getArrow(), target);
        verify(second).setCancelled(true);
        verify(effects, times(1)).addEffect(eq(target), eq(EffectTypes.SILENCE), anyLong());
    }

    @Test
    @DisplayName("a shot nobody prepared is a plain arrow: no cooldown, nothing carried")
    void unpreparedShot() {
        shoot(alice, arrow(alice));
        assertTrue(tracked.isEmpty());
        verify(costs, never()).startCooldown(any(), any(), anyInt());
    }

    @Test
    @DisplayName("Echo doesn't claim a prepared arrow, whose use only readies the next shot")
    void echoSkipsPreparedArrows() {
        final Map<String, SkillAugment> catalogue = new HashMap<>();
        AugmentCatalogue.all().forEach(augment -> catalogue.put(augment.getId(), augment));
        worn.put(alice.getUniqueId(),
                List.of(new SkillAugmentTier(catalogue.get("echo"), 1, mock(AugmentItemTypes.class))));
        assertNull(override(alice));
    }

    // MARK: Helpers

    private SkillInteractionBinding override(Player player) {
        return overrides.override(player, skill, SkillType.BOW, interaction);
    }

    /** The left click: what the skill's own start, or the override's, does once the use is paid for. */
    private void prepare(Player player) {
        final SkillInteractionBinding replaced = override(player);
        final UnaryOperator<ProjectileModifiers> change = replaced == null ? UnaryOperator.identity()
                : assertInstanceOf(ProjectileOverride.class, replaced).getChange();
        interaction.fire(player, 3, new InteractionContext(), player.getLocation().getDirection(), change);
    }

    private Arrow arrow(Player player) {
        final Arrow arrow = player.getWorld().spawn(player.getEyeLocation(), Arrow.class);
        arrow.setShooter(player);
        arrow.setVelocity(new Vector(0, 0, 3));
        return arrow;
    }

    private void shoot(Player player, Arrow arrow) {
        final EntityShootBowEvent event = mock(EntityShootBowEvent.class);
        when(event.getProjectile()).thenReturn(arrow);
        when(event.getForce()).thenReturn(1.0f);
        run(background(0), player, context -> context.set(InputMeta.BOW_SHOOT_EVENT, event));
    }

    private DamageEvent hit(Player player, Arrow arrow, LivingEntity damagee) {
        final DamageEvent event = mock(DamageEvent.class);
        when(event.getProjectile()).thenReturn(arrow);
        when(event.isDamageeLiving()).thenReturn(true);
        when(event.getLivingDamagee()).thenReturn(damagee);
        when(event.getDamage()).thenReturn(6.0);
        run(background(1), player, context -> context.set(InputMeta.DAMAGE_EVENT, event));
        return event;
    }

    private SkillInteraction<SilencingArrow> background(int index) {
        return interaction.getBackground().get(index);
    }

    private static SkillDamageModifier.Multiplier captureMultiplier(DamageEvent event) {
        final org.mockito.ArgumentCaptor<SkillDamageModifier.Multiplier> captor =
                org.mockito.ArgumentCaptor.forClass(SkillDamageModifier.Multiplier.class);
        verify(event).addModifier(captor.capture());
        return captor.getValue();
    }

    private static void run(SkillInteraction<?> interaction, Player player,
                            java.util.function.Consumer<InteractionContext> setup) {
        final InteractionActor actor = mock(InteractionActor.class);
        when(actor.getEntity()).thenReturn(player);
        final InteractionContext context = new InteractionContext();
        context.startExecution();
        context.set(InputMeta.FIRST_RUN, true);
        setup.accept(context);
        final InteractionResult result = interaction.execute(actor, context, null, null);
        assertTrue(result.isSuccess(), "ran: " + result);
    }
}
