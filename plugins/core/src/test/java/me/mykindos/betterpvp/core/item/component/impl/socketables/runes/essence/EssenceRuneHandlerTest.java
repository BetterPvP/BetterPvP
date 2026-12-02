package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.essence;

import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.energy.events.EnergyEvent;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.damage;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.holding;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("Essence gives a player energy back for each hit with its weapon")
class EssenceRuneHandlerTest {

    private final EssenceRune rune = new EssenceRune(() -> null);
    private final ComponentLookupService lookup = lookup();
    private final EnergyService energy = mock(EnergyService.class);
    private final EssenceRuneHandler handler = new EssenceRuneHandler(rune, lookup, energy);

    @BeforeEach
    void startServer() {
        MockBukkit.mock();
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a melee hit, or an arrow from its bow, restores ten energy with a chime")
    void hitsRestoreEnergy() {
        final Player fighter = holding(mock(Player.class), socketed(lookup, rune));
        handler.onPostDamage(damage(fighter, mock(Zombie.class), DamageCauseCategory.MELEE));
        verify(energy).regenerateEnergy(fighter, 10.0, EnergyEvent.Cause.CUSTOM);
        verify(fighter).playSound(any(Sound.class));

        final Player archer = holding(mock(Player.class), plain());
        final ItemStack bow = socketed(lookup, rune);
        final Arrow arrow = mock(Arrow.class);
        when(arrow.getWeapon()).thenReturn(bow);
        final DamageEvent shot = damage(archer, mock(Zombie.class), DamageCauseCategory.RANGED);
        when(shot.getProjectile()).thenReturn(arrow);
        handler.onPostDamage(shot);
        verify(energy).regenerateEnergy(archer, 10.0, EnergyEvent.Cause.CUSTOM);
    }

    @Test
    @DisplayName("mobs, other causes and weapons without the rune restore nothing")
    void othersRestoreNothing() {
        final DamageEvent mob = damage(holding(mock(Zombie.class), socketed(lookup, rune)), mock(Zombie.class),
                DamageCauseCategory.MELEE);
        final DamageEvent fall = damage(holding(mock(Player.class), socketed(lookup, rune)), mock(Zombie.class));
        final DamageEvent unruned = damage(holding(mock(Player.class), plain()), mock(Zombie.class),
                DamageCauseCategory.MELEE);
        final DamageEvent unequipped = damage(mock(Player.class), mock(Zombie.class), DamageCauseCategory.MELEE);
        final DamageEvent noTarget = damage(holding(mock(Player.class), socketed(lookup, rune)), null,
                DamageCauseCategory.MELEE);
        final DamageEvent thrown = damage(holding(mock(Player.class), socketed(lookup, rune)), mock(LivingEntity.class),
                DamageCauseCategory.RANGED);

        for (DamageEvent event : List.of(mob, fall, unruned, unequipped, noTarget, thrown)) {
            handler.onPostDamage(event);
        }
        verifyNoInteractions(energy);
    }
}
