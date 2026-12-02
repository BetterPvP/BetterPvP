package me.mykindos.betterpvp.core.interaction;

import me.mykindos.betterpvp.core.cooldowns.Cooldown;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** An interaction that costs energy and goes on cooldown once it succeeds. */
class CooldownInteractionTest {

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final InteractionActor actor = mock(InteractionActor.class);
    private final Player player = mock(Player.class);
    private final InteractionContext context = new InteractionContext();
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(actor.isPlayer()).thenReturn(true);
        when(actor.getEntity()).thenReturn(player);
        when(player.getUniqueId()).thenReturn(id);
    }

    @Test
    void theCooldownNameDefaultsToTheTidiedName() {
        assertEquals("Ground Pound", new Ability("ground_pound", 5, 0).getCooldownName());
        assertEquals("pound", new Ability("ground_pound", "pound", 5, 0).getCooldownName());
    }

    @Test
    void notEnoughEnergyFailsBeforeAnythingElse() {
        final Ability ability = new Ability("slam", 5, 30);

        final InteractionResult result = ability.execute(actor, context, null, null);

        assertEquals(new InteractionResult.Fail(InteractionResult.FailReason.ENERGY), result);
        assertEquals(0, ability.runs);
        verifyNoInteractions(cooldowns);
    }

    @Test
    void aPlayerStillOnCooldownIsToldOnlyWhenTheCooldownAsksForIt() {
        final Ability ability = new Ability("slam", 5, 0);
        when(cooldowns.hasCooldown(player, "Slam")).thenReturn(true);
        final ConcurrentHashMap<String, Cooldown> map = new ConcurrentHashMap<>();
        map.put("Slam", new Cooldown("Slam", 5, System.currentTimeMillis(), true, false));
        when(cooldowns.getObject(id)).thenReturn(Optional.of(map));

        assertEquals(new InteractionResult.Fail(InteractionResult.FailReason.COOLDOWN), ability.execute(actor, context, null, null));
        verify(cooldowns, never()).informCooldown(player, "Slam");

        map.put("Slam", new Cooldown("Slam", 5, System.currentTimeMillis(), true, true));
        ability.execute(actor, context, null, null);
        verify(cooldowns).informCooldown(player, "Slam");
        assertEquals(0, ability.runs);
    }

    @Test
    void readyWithEnoughEnergyItRuns() {
        final Ability ability = new Ability("slam", 5, 10);
        when(actor.hasEnergy(10)).thenReturn(true);

        assertEquals(InteractionResult.Success.ADVANCE, ability.execute(actor, context, null, null));
        assertEquals(1, ability.runs);
    }

    @Test
    void aMobIsNeverHeldBackByCooldowns() {
        final Ability ability = new Ability("slam", 5, 0);
        when(actor.isPlayer()).thenReturn(false);
        when(actor.getEntity()).thenReturn(mock(LivingEntity.class));

        assertEquals(InteractionResult.Success.ADVANCE, ability.execute(actor, context, null, null));
        ability.then(actor, context, InteractionResult.Success.ADVANCE, null, null);
        verifyNoInteractions(cooldowns);
    }

    @Test
    void succeedingWithoutAnItemStartsAPlainCooldownAndSpendsEnergy() {
        final Ability ability = new Ability("slam", 5, 10);

        ability.then(actor, context, InteractionResult.Success.ADVANCE, null, null);

        verify(cooldowns).use(player, "Slam", 5.0, true, true, false, true);
        verify(actor).useEnergy("Slam", 10, true);
    }

    @Test
    void failingStartsNoCooldown() {
        final Ability ability = new Ability("slam", 5, 10);

        ability.then(actor, context, new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS), null, null);

        verifyNoInteractions(cooldowns);
        verify(actor, never()).useEnergy(anyString(), anyDouble(), anyBoolean());
    }

    @Test
    void anItemCooldownShowsOnlyWhileThatItemIsHeld() {
        final Ability ability = new Ability("slam", 5, 0);
        final BaseItem hammer = mock(BaseItem.class);
        final ItemInstance item = item(hammer);

        ability.then(actor, context, InteractionResult.Success.ADVANCE, item, null);

        verify(cooldowns).use(player, "Slam", 5.0, true, true, false, hammer);
    }

    @Test
    void aSoleNamedAbilityRegistersItsNameAndShowsWhileHeld() {
        final Shown smite = new Shown("smite", 5);
        final BaseItem hammer = mock(BaseItem.class);
        when(hammer.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(
                InteractionContainerComponent.builder().root(InteractionInputs.LEFT_CLICK, smite)
                        .root(InteractionInputs.RIGHT_CLICK, new Shown("rest", 0)).build()));

        smite.then(actor, context, InteractionResult.Success.ADVANCE, item(hammer), null);

        verify(cooldowns).registerDisplayName("Smite", Component.text("smite"));
        verify(cooldowns).use(player, "Smite", 5.0, true, true, false, hammer);
    }

    @Test
    void namedAbilitiesSharingAnItemShareOneActionBar() {
        final Shown smite = new Shown("smite", 5);
        final BaseItem hammer = mock(BaseItem.class);
        when(hammer.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.of(
                InteractionContainerComponent.builder().root(InteractionInputs.LEFT_CLICK, smite)
                        .root(InteractionInputs.RIGHT_CLICK, new Shown("quake", 8))
                        .hiddenRoot(InteractionInputs.SWAP_HAND, new Ability("hidden", 3, 0)).build()));

        smite.then(actor, context, InteractionResult.Success.ADVANCE, item(hammer), null);

        // Roots come back in no promised order, so only which siblings share the bar is checked
        final ArgumentCaptor<List<String>> siblings = ArgumentCaptor.captor();
        verify(cooldowns).useWithSiblingActionBar(eq(player), eq("Smite"), eq(5.0), eq(true), eq(true), eq(false),
                eq(hammer), siblings.capture(), eq(1000));
        assertEquals(Set.of("Smite", "Quake"), Set.copyOf(siblings.getValue()));
        assertEquals(2, siblings.getValue().size());
        verify(cooldowns, never()).use(any(), anyString(), anyDouble(), anyBoolean(), anyBoolean(), anyBoolean(),
                any(BaseItem.class));
    }

    @Test
    void aNamedAbilityOnAnItemWithoutInteractionsFallsBackToTheItemGate() {
        final Shown smite = new Shown("smite", 5);
        final BaseItem hammer = mock(BaseItem.class);
        when(hammer.getComponent(InteractionContainerComponent.class)).thenReturn(Optional.empty());

        smite.then(actor, context, InteractionResult.Success.ADVANCE, item(hammer), null);

        verify(cooldowns).use(player, "Smite", 5.0, true, true, false, hammer);
    }

    private static ItemInstance item(BaseItem base) {
        final ItemInstance item = mock(ItemInstance.class);
        when(item.getBaseItem()).thenReturn(base);
        return item;
    }

    private class Ability extends CooldownInteraction {

        private final double cooldown;
        private final double energy;
        private int runs;

        private Ability(String name, double cooldown, double energy) {
            super(name, cooldowns);
            this.cooldown = cooldown;
            this.energy = energy;
        }

        private Ability(String name, String cooldownName, double cooldown, double energy) {
            super(name, cooldownName, cooldowns);
            this.cooldown = cooldown;
            this.energy = energy;
        }

        @Override
        public double getCooldown(InteractionActor actor) {
            return cooldown;
        }

        @Override
        public double getEnergyCost() {
            return energy;
        }

        @Override
        protected @NotNull InteractionResult doCooldownExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                                @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
            runs++;
            return InteractionResult.Success.ADVANCE;
        }
    }

    private final class Shown extends Ability implements DisplayedInteraction {

        private Shown(String name, double cooldown) {
            super(name, cooldown, 0);
        }

        @Override
        public @NotNull Component getDisplayName() {
            return Component.text(getName());
        }

        @Override
        public @NotNull Component getDisplayDescription() {
            return Component.empty();
        }
    }
}
