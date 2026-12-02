package me.mykindos.betterpvp.core.item.component.impl.socketables.gems;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import jakarta.inject.Provider;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.modifiers.DamageOperator;
import me.mykindos.betterpvp.core.cooldowns.Cooldown;
import me.mykindos.betterpvp.core.cooldowns.events.CooldownEvent;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.energy.events.UpdateMaxEnergyEvent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.diamond.DiamondGem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.diamond.DiamondGemHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.emerald.EmeraldGem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.emerald.EmeraldGemHandler;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.ruby.RubyGem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.sapphire.SapphireGem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.gems.sapphire.SapphireGemHandler;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.List;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.damage;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.modifiers;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.wearing;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Gems and their handlers have package-private constructors in one package each, so they are built reflectively.
 */
@DisplayName("Gems shorten cooldowns, raise damage and add energy")
class GemHandlersTest {

    private final ComponentLookupService lookup = lookup();

    @Test
    @DisplayName("a diamond in the main hand takes a third off each cooldown, and nothing else does")
    void diamondShortensCooldowns() throws ReflectiveOperationException {
        final DiamondGem diamond = construct(DiamondGem.class, (Provider<?>) () -> null);
        final DiamondGemHandler handler = construct(DiamondGemHandler.class, diamond, lookup);

        final Cooldown shortened = cooldown(handler, socketed(lookup, diamond));
        verify(shortened).setSeconds(10 * (1 - 0.33));

        verify(cooldown(handler, plain()), never()).setSeconds(anyDouble());
        verify(cooldown(handler, air()), never()).setSeconds(anyDouble());
        verify(cooldown(handler, null), never()).setSeconds(anyDouble());
        verify(cooldown(handler, socketed(lookup, gem(EmeraldGem.class))), never()).setSeconds(anyDouble());
    }

    @Test
    @DisplayName("an emerald in a player's main hand raises their damage by a fifth")
    void emeraldRaisesDamage() throws ReflectiveOperationException {
        final EmeraldGem emerald = gem(EmeraldGem.class);
        final EmeraldGemHandler handler = construct(EmeraldGemHandler.class, emerald, lookup);

        final DamageEvent hit = damage(player(socketed(lookup, emerald)), mock(Zombie.class), DamageCauseCategory.MELEE);
        handler.onDamage(hit);
        assertEquals(DamageOperator.MULTIPLIER, modifiers(hit).getFirst().getDamageOperator());
        assertEquals(1.2, modifiers(hit).getFirst().getDamageOperand(), 1e-9);

        final DamageEvent mob = damage(mock(Zombie.class), mock(Zombie.class), DamageCauseCategory.MELEE);
        final DamageEvent bare = damage(player(air()), mock(Zombie.class), DamageCauseCategory.MELEE);
        final DamageEvent plain = damage(player(plain()), mock(Zombie.class), DamageCauseCategory.MELEE);
        for (DamageEvent event : List.of(mob, bare, plain)) {
            handler.onDamage(event);
            assertEquals(List.of(), modifiers(event));
        }
    }

    @Test
    @DisplayName("each energy stat on worn sapphires adds to the maximum, and anything else leaves it alone")
    void sapphireAddsEnergy() throws ReflectiveOperationException {
        final EnergyService energy = mock(EnergyService.class);
        final SapphireGemHandler handler = construct(SapphireGemHandler.class, energy, lookup);
        final SapphireGem sapphire = gem(SapphireGem.class);

        final Player wearer = wearing(mock(Player.class), socketed(lookup, sapphire), socketed(lookup, sapphire,
                gem(RubyGem.class)), plain(), air());
        assertEquals(200.0, newMax(handler, wearer));

        final Player rubyOnly = wearing(mock(Player.class), socketed(lookup, gem(RubyGem.class)), null);
        final UpdateMaxEnergyEvent unchanged = mock(UpdateMaxEnergyEvent.class);
        when(unchanged.getPlayer()).thenReturn(rubyOnly);
        handler.onEnergyUpdate(unchanged);
        verify(unchanged, never()).setNewMax(anyDouble());
    }

    @Test
    @DisplayName("a player changing armour or joining has their maximum energy worked out again")
    void sapphireRecountsOnChange() throws ReflectiveOperationException {
        final EnergyService energy = mock(EnergyService.class);
        final SapphireGemHandler handler = construct(SapphireGemHandler.class, energy, lookup);
        final Player player = mock(Player.class);

        final EntityEquipmentChangedEvent changed = mock(EntityEquipmentChangedEvent.class);
        when(changed.getEntity()).thenReturn(player);
        handler.onEquip(changed);
        handler.onJoin(new PlayerJoinEvent(player, (Component) null));
        verify(energy, times(2)).updateMax(player);

        final EnergyService unused = mock(EnergyService.class);
        final SapphireGemHandler mobHandler = construct(SapphireGemHandler.class, unused, lookup);
        final EntityEquipmentChangedEvent mob = mock(EntityEquipmentChangedEvent.class);
        when(mob.getEntity()).thenReturn(mock(LivingEntity.class));
        mobHandler.onEquip(mob);
        verifyNoInteractions(unused);
    }

    private static double newMax(SapphireGemHandler handler, Player player) {
        final UpdateMaxEnergyEvent event = mock(UpdateMaxEnergyEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getNewMax()).thenReturn(150.0);
        final double[] max = {150.0};
        doAnswer(invocation -> max[0] = invocation.getArgument(0)).when(event).setNewMax(anyDouble());
        handler.onEnergyUpdate(event);
        return max[0];
    }

    private static Cooldown cooldown(DiamondGemHandler handler, ItemStack mainHand) {
        final Cooldown cooldown = mock(Cooldown.class);
        when(cooldown.getSeconds()).thenReturn(10.0);
        final Player player = player(mainHand);
        final CooldownEvent event = mock(CooldownEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getCooldown()).thenReturn(cooldown);
        handler.onCooldown(event);
        return cooldown;
    }

    private static Player player(ItemStack mainHand) {
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemInMainHand()).thenReturn(mainHand);
        final Player player = mock(Player.class);
        when(player.getInventory()).thenReturn(inventory);
        return player;
    }

    private static ItemStack air() {
        final ItemStack air = mock(ItemStack.class);
        when(air.getType()).thenReturn(Material.AIR);
        return air;
    }

    private static <T extends Socketable> T gem(Class<T> type) throws ReflectiveOperationException {
        return construct(type, (Provider<?>) () -> null);
    }

    @SuppressWarnings("unchecked")
    private static <T> T construct(Class<?> type, Object... arguments) throws ReflectiveOperationException {
        final Constructor<?> constructor = type.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        return (T) constructor.newInstance(arguments);
    }
}
