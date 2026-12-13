package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.greed;

import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.framework.economy.CoinDropEvent;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.holding;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Greed makes a player killed by its weapon drop more coins")
class GreedRuneHandlerTest {

    private final GreedRune rune = new GreedRune(() -> null);
    private final ComponentLookupService lookup = lookup();
    private final DamageLogManager damageLogs = mock(DamageLogManager.class);
    private final GreedRuneHandler handler = new GreedRuneHandler(rune, damageLogs, lookup);

    @Test
    @DisplayName("a victim last hit in melee by the rune's weapon drops 10% more, on top of other bonuses")
    void meleeKillsDropMore() {
        final CoinDropEvent event = drop(holding(mock(LivingEntity.class), socketed(lookup, rune)),
                DamageCauseCategory.MELEE);
        event.setPercentageBonus(0.05);

        handler.onCoinDrop(event);

        assertEquals(0.15, event.getPercentageBonus(), 1e-9);
    }

    @Test
    @DisplayName("no killer, a ranged kill, a weapon without the rune or a killer with no equipment add nothing")
    void otherDeathsAddNothing() {
        final Player victim = mock(Player.class);
        final CoinDropEvent unlogged = new CoinDropEvent(victim, 100);
        handler.onCoinDrop(unlogged);
        assertEquals(0.0, unlogged.getPercentageBonus());

        assertEquals(0.0, bonus(drop(null, DamageCauseCategory.MELEE)));
        assertEquals(0.0, bonus(drop(holding(mock(LivingEntity.class), socketed(lookup, rune)),
                DamageCauseCategory.RANGED)));
        assertEquals(0.0, bonus(drop(holding(mock(LivingEntity.class), plain()), DamageCauseCategory.MELEE)));
        assertEquals(0.0, bonus(drop(mock(LivingEntity.class), DamageCauseCategory.MELEE)));
    }

    private double bonus(CoinDropEvent event) {
        handler.onCoinDrop(event);
        return event.getPercentageBonus();
    }

    private CoinDropEvent drop(LivingEntity killer, DamageCauseCategory category) {
        final Player victim = mock(Player.class);
        final DamageCause cause = mock(DamageCause.class);
        when(cause.getCategories()).thenReturn(Set.of(category));
        final DamageLog log = mock(DamageLog.class);
        when(log.getDamager()).thenReturn(killer);
        when(log.getDamageCause()).thenReturn(cause);
        when(damageLogs.getLastDamage(victim)).thenReturn(log);
        return new CoinDropEvent(victim, 100);
    }
}
