package me.mykindos.betterpvp.shops.auctionhouse;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.economy.ledger.LedgerParty;
import me.mykindos.betterpvp.core.framework.economy.ledger.Movement;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.auctionhouse.repository.AuctionRepository;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.plugin.PluginManager;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A buy waiting on the ledger and a cancel by the seller must not both hand the item over. */
class AuctionManagerRaceTest {

    private static final String OPEN = "open";
    private static final String SOLD = "sold";
    private static final String CANCELLED = "cancelled";

    private final UUID seller = UUID.randomUUID();
    private final UUID buyerId = UUID.randomUUID();
    private final List<UUID> deliveredTo = new CopyOnWriteArrayList<>();
    private final ControlledLedger ledger = new ControlledLedger();
    private final AtomicReference<String> row = new AtomicReference<>(OPEN);

    private AuctionRepository repository;
    private AuctionManager manager;
    private Player buyer;
    private Player sellerPlayer;
    private Auction auction;

    @BeforeAll
    static void server() throws ReflectiveOperationException {
        if (Bukkit.getServer() == null) {
            final Server server = mock(Server.class, RETURNS_DEEP_STUBS);
            when(server.getPluginManager()).thenReturn(mock(PluginManager.class));
            // setServer would boot Paper's build info, which a plugin's test classpath can't
            final Field field = Bukkit.class.getDeclaredField("server");
            field.setAccessible(true);
            field.set(null, server);
        }
    }

    @BeforeEach
    void setUp() {
        repository = mock(AuctionRepository.class);
        final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        buyer = mock(Player.class);
        sellerPlayer = mock(Player.class);
        when(buyer.getUniqueId()).thenReturn(buyerId);
        when(sellerPlayer.getUniqueId()).thenReturn(seller);
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getUniqueId()).thenReturn(buyerId);
        when(clientManager.search().online(buyer).getGamer()).thenReturn(gamer);

        // The row the database keeps: the first claim of an open auction wins it
        when(repository.claimSale(any())).thenAnswer(call -> CompletableFuture.completedFuture(row.compareAndSet(OPEN, SOLD)));
        when(repository.claimCancel(any())).thenAnswer(call -> CompletableFuture.completedFuture(row.compareAndSet(OPEN, CANCELLED)));
        when(repository.releaseSale(any())).thenAnswer(call -> {
            row.compareAndSet(SOLD, OPEN);
            return CompletableFuture.completedFuture(null);
        });

        // A plugin that is not enabled runs main-thread tasks in place
        manager = new AuctionManager(mock(ItemRegistry.class), mock(ItemFactory.class), clientManager, repository, ledger,
                mock(Shops.class));
        manager.setDeliveryService(new IAuctionDeliveryService() {
            @Override
            public CompletableFuture<Boolean> deliverAuction(UUID target, Auction delivered) {
                deliveredTo.add(target);
                return CompletableFuture.completedFuture(true);
            }

            @Override
            public CompletableFuture<Boolean> deliverCurrency(UUID target, int amount, String reference) {
                return CompletableFuture.completedFuture(true);
            }
        });

        auction = new Auction(1L, seller, mock(ItemStack.class));
        auction.setSellPrice(100);
        auction.setExpiryTime(System.currentTimeMillis() + 60_000);
        manager.getActiveAuctions().add(auction);
    }

    @Test
    void aCancelWhileTheBuyIsWaitingOnTheLedgerDeliversTheItemOnce() {
        manager.buyAuction(buyer, auction);
        manager.cancelAuction(sellerPlayer, auction);
        ledger.answer(LedgerStatus.POSTED);

        assertEquals(List.of(buyerId), deliveredTo, "the item was handed to " + deliveredTo);
    }

    @Test
    void aBuyOfAnAuctionCancelledOnAnotherServerTakesNoPayment() {
        row.set(CANCELLED);

        manager.buyAuction(buyer, auction);

        assertEquals(0, ledger.pending.size());
        assertEquals(List.of(), deliveredTo);
    }

    @Test
    void aPaymentThatFailsLeavesTheAuctionOpenForItsSeller() {
        manager.buyAuction(buyer, auction);
        ledger.answer(LedgerStatus.INSUFFICIENT_FUNDS);
        assertEquals(OPEN, row.get());

        manager.cancelAuction(sellerPlayer, auction);
        assertEquals(List.of(seller), deliveredTo);
    }

    @Test
    void aBuyWhoseAnswerWasLostKeepsTheListingAndCompletesWhenTheLedgerAnswers() {
        manager.buyAuction(buyer, auction);
        // The payment may have landed, so the listing stays the buyer's and is asked for again
        ledger.answer(LedgerStatus.UNAVAILABLE);
        assertEquals(SOLD, row.get());

        manager.cancelAuction(sellerPlayer, auction);
        assertEquals(List.of(), deliveredTo);

        ledger.answer(LedgerStatus.POSTED);
        assertEquals(List.of(buyerId), deliveredTo);
    }

    /** Holds each posting until the test answers it. */
    private static final class ControlledLedger implements Ledger {

        private final List<CompletableFuture<LedgerReceipt>> pending = new CopyOnWriteArrayList<>();

        void answer(LedgerStatus status) {
            pending.forEach(future -> future.complete(LedgerReceipt.of(status)));
        }

        @Override
        public @NotNull CompletableFuture<LedgerReceipt> post(@NotNull List<Movement> movements, @Nullable String reference) {
            final CompletableFuture<LedgerReceipt> future = new CompletableFuture<>();
            pending.add(future);
            return future;
        }

        @Override
        public @NotNull CompletableFuture<LedgerReceipt> open(@NotNull LedgerParty party) {
            return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.POSTED));
        }

        @Override
        public boolean isAvailable() {
            return true;
        }
    }
}
