package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.slayer;

import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.modifiers.DamageOperator;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.damage;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.holding;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.modifiers;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

@DisplayName("Slayer adds flat melee damage against mobs only")
class SlayerRuneHandlerTest {

    private final SlayerRune rune = new SlayerRune(() -> null);
    private final ComponentLookupService lookup = lookup();
    private final SlayerRuneHandler handler = new SlayerRuneHandler(rune, lookup);

    @Test
    @DisplayName("a melee hit on a mob deals three more damage")
    void mobsTakeMore() {
        final DamageEvent event = damage(holding(mock(LivingEntity.class), socketed(lookup, rune)), mock(Zombie.class),
                DamageCauseCategory.MELEE);

        handler.onDamage(event);

        assertEquals(DamageOperator.FLAT, modifiers(event).getFirst().getDamageOperator());
        assertEquals(3.0, modifiers(event).getFirst().getDamageOperand());
    }

    @Test
    @DisplayName("players, ranged hits and weapons without the rune take nothing extra")
    void othersTakeNothing() {
        final LivingEntity slayer = holding(mock(LivingEntity.class), socketed(lookup, rune));
        final DamageEvent player = damage(slayer, mock(Player.class), DamageCauseCategory.MELEE);
        final DamageEvent ranged = damage(slayer, mock(Zombie.class), DamageCauseCategory.RANGED);
        final DamageEvent unruned = damage(holding(mock(LivingEntity.class), plain()), mock(Zombie.class),
                DamageCauseCategory.MELEE);
        final DamageEvent unequipped = damage(mock(LivingEntity.class), mock(Zombie.class), DamageCauseCategory.MELEE);
        final DamageEvent nobody = damage(null, mock(Zombie.class), DamageCauseCategory.MELEE);

        for (DamageEvent event : List.of(player, ranged, unruned, unequipped, nobody)) {
            handler.onDamage(event);
            assertEquals(List.of(), modifiers(event));
        }
    }
}
