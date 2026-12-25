package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.clans.core.storage.LocalClanInventories;
import me.mykindos.betterpvp.clans.clans.core.storage.ServiceClanInventories;
import me.mykindos.betterpvp.clans.clans.pillage.PillageHandler;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanPillageStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.framework.economy.ledger.InProcessLedger;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.ledger.LedgerPosting;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClanWritingTest {

    private static final LocalClanWriter LOCAL_WRITER = mock(LocalClanWriter.class);
    private static final ServiceClanWriter SERVICE_WRITER = mock(ServiceClanWriter.class);
    private static final LocalClanBank LOCAL_BANK = mock(LocalClanBank.class);
    private static final ServiceClanBank SERVICE_BANK = mock(ServiceClanBank.class);
    private static final LocalClanInventories LOCAL_INVENTORIES = mock(LocalClanInventories.class);
    private static final ServiceClanInventories SERVICE_INVENTORIES = mock(ServiceClanInventories.class);

    @Test
    @DisplayName("Role all writes clans and their coins on the server itself")
    void roleAllWritesInProcess() {
        final RoleGate roles = new RoleGate(ServerRole.ALL);

        assertFalse(ClanWritingModule.networked(ServerRole.ALL));
        assertEquals(LOCAL_WRITER, ClanWritingModule.writer(roles, () -> LOCAL_WRITER, () -> SERVICE_WRITER));
        assertEquals(LOCAL_BANK, ClanWritingModule.bank(roles, () -> LOCAL_BANK, () -> SERVICE_BANK));
        assertEquals(LOCAL_INVENTORIES,
                ClanWritingModule.inventories(roles, () -> LOCAL_INVENTORIES, () -> SERVICE_INVENTORIES));
    }

    @Test
    @DisplayName("Every other role writes through the services and listens from the start")
    void networkedRolesWriteThroughTheServices() {
        for (ServerRole role : List.of(ServerRole.RESOURCE, ServerRole.CAMP, ServerRole.DUNGEON, ServerRole.EVENT,
                ServerRole.SPAWN)) {
            final RoleGate roles = new RoleGate(role);

            assertTrue(ClanWritingModule.networked(role), role.getId());
            assertEquals(SERVICE_WRITER, ClanWritingModule.writer(roles, () -> LOCAL_WRITER, () -> SERVICE_WRITER),
                    role.getId());
            assertEquals(SERVICE_BANK, ClanWritingModule.bank(roles, () -> LOCAL_BANK, () -> SERVICE_BANK),
                    role.getId());
            assertEquals(SERVICE_INVENTORIES,
                    ClanWritingModule.inventories(roles, () -> LOCAL_INVENTORIES, () -> SERVICE_INVENTORIES),
                    role.getId());
        }
    }

    @Test
    @DisplayName("The in-process writer stores every clan record in the clan tables")
    @SuppressWarnings("unchecked")
    void theInProcessWriterStoresEveryRecord() {
        final ClanRepository repository = mock(ClanRepository.class);
        final ClanRelationStore relations = mock(ClanRelationStore.class);
        final ClanTerritoryStore territories = mock(ClanTerritoryStore.class);
        final LocalClanWriter writer = new LocalClanWriter(repository, mock(ClanMemberStore.class), relations,
                territories, mock(ClanPillageStore.class), mock(Provider.class), mock(PillageHandler.class), mock(ClanEventStore.class));
        final Clan clan = clan(1L);
        final ClanEnemy enemy = new ClanEnemy(clan(2L), 40);

        writer.saveProperty(clan, "ENERGY", 1200);
        writer.flushProperties(false);
        writer.setCore(clan, null);
        writer.setBanner(clan);
        writer.saveVault(clan);
        writer.saveMailbox(clan);
        writer.claim(clan, "world/ 1/ 2", null);
        writer.unclaim(clan, "world/ 1/ 2", null);
        writer.setDominance(clan, enemy);
        final ClanEnemy killedEnemy = new ClanEnemy(clan, 0);
        writer.killDominance(clan, enemy, enemy.getClan(), killedEnemy, 6);

        verify(repository).saveProperty(clan, "ENERGY", 1200);
        verify(repository).processPropertyUpdates(false);
        verify(repository).updateClanCore(clan);
        verify(repository).updateClanBanner(clan);
        verify(repository).updateClanVault(clan);
        verify(repository).updateClanMailbox(clan);
        verify(territories).saveClanTerritory(clan, "world/ 1/ 2");
        verify(territories).deleteClanTerritory(clan, "world/ 1/ 2");
        verify(relations, times(2)).updateDominance(clan, enemy);
        verify(relations).updateDominance(enemy.getClan(), killedEnemy);
    }

    @Test
    @DisplayName("The in-process bank moves a deposit at once and keeps the clan's balance in its properties")
    void theInProcessBankMovesADepositAtOnce() {
        final List<LedgerPosting> journal = new ArrayList<>();
        final LocalClanBank bank = new LocalClanBank(new InProcessLedger(journal::add));
        final Clan clan = clan(3L);
        when(clan.getBalance()).thenReturn(500);
        final Gamer gamer = gamer(200);

        final var answer = bank.move(LedgerParty.of(gamer), bank.account(clan), 150, "clan.bank.deposit");

        assertTrue(answer.isDone());
        assertTrue(answer.join().isPosted());
        verify(clan).setBalance(650);
        verify(gamer).saveProperty(GamerProperty.BALANCE, 50);
        assertEquals(1, journal.size());
    }

    @Test
    @DisplayName("The in-process bank refuses to withdraw more than the clan holds")
    void theInProcessBankRefusesAnOverdraw() {
        final LocalClanBank bank = new LocalClanBank(new InProcessLedger(posting -> { }));
        final Clan clan = clan(4L);
        when(clan.getBalance()).thenReturn(100);

        final LedgerReceipt receipt = bank.move(bank.account(clan), LedgerParty.of(gamer(0)), 101, "clan.bank.withdraw")
                .join();

        assertEquals(LedgerStatus.INSUFFICIENT_FUNDS, receipt.getStatus());
        verify(clan, never()).setBalance(anyInt());
    }

    private static Clan clan(long id) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(id);
        // A core that hasn't been placed, which the writer records as removed
        when(clan.getCore()).thenReturn(mock(ClanCore.class));
        return clan;
    }

    private static Gamer gamer(int balance) {
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getUniqueId()).thenReturn(UUID.randomUUID());
        when(gamer.getBalance()).thenReturn(balance);
        return gamer;
    }
}
