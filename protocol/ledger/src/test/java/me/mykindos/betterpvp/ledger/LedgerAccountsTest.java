package me.mykindos.betterpvp.ledger;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Only player and clan accounts hold coins someone owns, and the names carry what they belong to. */
class LedgerAccountsTest {

    @Test
    void playerAndClanAccountsAreHeld() {
        final String player = LedgerAccounts.player(UUID.randomUUID());
        final String clan = LedgerAccounts.clan(42);

        assertTrue(LedgerAccounts.isPlayer(player));
        assertFalse(LedgerAccounts.isClan(player));
        assertTrue(LedgerAccounts.isClan(clan));
        assertFalse(LedgerAccounts.isPlayer(clan));
        assertTrue(LedgerAccounts.isHeld(player));
        assertTrue(LedgerAccounts.isHeld(clan));
    }

    @Test
    void systemAccountsAreNotHeld() {
        for (String account : List.of(LedgerAccounts.OPENING, LedgerAccounts.SHOP, LedgerAccounts.AUCTION_HOUSE,
                LedgerAccounts.WORLD, LedgerAccounts.LOOT, LedgerAccounts.DAILY, LedgerAccounts.ADMIN,
                LedgerAccounts.CAMP)) {
            assertFalse(LedgerAccounts.isHeld(account), account);
        }
    }

    @Test
    void aClanAccountGivesBackItsClan() {
        assertEquals(42L, LedgerAccounts.clanOf(LedgerAccounts.clan(42)));
        assertEquals(Long.MAX_VALUE, LedgerAccounts.clanOf(LedgerAccounts.clan(Long.MAX_VALUE)));
    }

    @Test
    void aPlayerAccountNamesItsPlayer() {
        final UUID player = UUID.randomUUID();

        assertEquals("player:" + player, LedgerAccounts.player(player));
    }

    @Test
    void thePlayerIsReadBackOutOfTheirAccount() {
        final UUID player = UUID.randomUUID();

        assertEquals(player, LedgerAccounts.playerOf(LedgerAccounts.player(player)));
        assertThrows(IllegalArgumentException.class, () -> LedgerAccounts.playerOf("player:nobody"));
    }
}
