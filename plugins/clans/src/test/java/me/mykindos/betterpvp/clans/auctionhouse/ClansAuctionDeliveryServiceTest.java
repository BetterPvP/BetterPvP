package me.mykindos.betterpvp.clans.auctionhouse;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.mailbox.ClanMailbox;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.core.storage.LockAnswer;
import me.mykindos.betterpvp.clans.clans.writer.ClanBank;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.shops.auctionhouse.Auction;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionState;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** An auction item counts as delivered only once the mailbox holding it is stored. */
class ClansAuctionDeliveryServiceTest {

    private final UUID buyer = UUID.randomUUID();
    private final ClanInventories inventories = mock(ClanInventories.class);
    private final ItemStack item = mock(ItemStack.class);
    private ClanMailbox mailbox;
    private ClansAuctionDeliveryService delivery;
    private Auction auction;
    private Field serverField;
    private Object previousServer;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        final Server server = mock(Server.class, RETURNS_DEEP_STUBS);
        when(server.getPlayer(buyer)).thenReturn(null);
        serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        previousServer = serverField.get(null);
        serverField.set(null, server);

        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        mailbox = new ClanMailbox(clan);
        when(clan.getCore().getMailbox()).thenReturn(mailbox);
        final ClanManager clans = mock(ClanManager.class);
        when(clans.getClanByPlayer(buyer)).thenReturn(Optional.of(clan));
        when(inventories.open(eq(clan), eq(ClanInventories.Inventory.MAILBOX), any()))
                .thenReturn(CompletableFuture.completedFuture(LockAnswer.taken()));

        delivery = new ClansAuctionDeliveryService(clans, mock(ItemFactory.class), inventories, mock(ClanBank.class),
                Runnable::run);
        auction = new Auction(1L, UUID.randomUUID(), item);
        auction.setState(AuctionState.PAID);
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        serverField.set(null, previousServer);
    }

    @Test
    void aMailboxSaveThatFailsIsNotADeliveryAndTheNextTryPutsTheItemInOnce() {
        when(inventories.close(any(), eq(ClanInventories.Inventory.MAILBOX)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("not stored")))
                .thenReturn(CompletableFuture.completedFuture(null));

        assertFalse(delivery.deliverAuction(buyer, auction).join(), "the item counted as delivered before it was stored");
        assertEquals(List.of(), mailbox.getContents(), "the unsaved copy stayed in the mailbox");

        assertTrue(delivery.deliverAuction(buyer, auction).join());
        assertEquals(List.of(item), mailbox.getContents());
    }

    @Test
    void aDeliveryWaitsForTheMailboxSave() {
        final CompletableFuture<Void> save = new CompletableFuture<>();
        when(inventories.close(any(), eq(ClanInventories.Inventory.MAILBOX))).thenReturn(save);

        final CompletableFuture<Boolean> delivered = delivery.deliverAuction(buyer, auction);
        assertFalse(delivered.isDone());

        save.complete(null);
        assertTrue(delivered.join());
    }
}
