package me.mykindos.betterpvp.shops.auctionhouse;

import me.mykindos.betterpvp.core.client.Client;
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
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * One listing on an auction house whose database row, ledger and deliveries are under the test's control. The row
 * behaves as the real claim does: the first claim of an open auction wins it.
 */
public final class AuctionFixture {

    public static final String OPEN = "open";
    public static final String SOLD = "sold";
    public static final String CANCELLED = "cancelled";

    public final UUID seller = UUID.randomUUID();
    public final UUID buyerId = UUID.randomUUID();
    public final List<UUID> deliveredTo = new CopyOnWriteArrayList<>();
    /** Each seller paid proceeds, once per landed payment. */
    public final List<UUID> proceedsPaidTo = new CopyOnWriteArrayList<>();
    /** Whether a proceeds payment lands, as when the seller's account cannot be found. */
    public volatile boolean proceedsLand = true;
    public final ControlledLedger ledger = new ControlledLedger();
    public final AtomicReference<String> row = new AtomicReference<>(OPEN);
    /** The row's delivered flag, which every server holding the listing shares. */
    public final AtomicBoolean deliveredRow = new AtomicBoolean();
    public final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    public final Player buyer = mock(Player.class);
    public final Player sellerPlayer = mock(Player.class);
    public final AuctionManager manager;
    public final Auction auction;

    public AuctionFixture() {
        installServer();
        final AuctionRepository repository = mock(AuctionRepository.class);
        when(buyer.getUniqueId()).thenReturn(buyerId);
        when(sellerPlayer.getUniqueId()).thenReturn(seller);
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getUniqueId()).thenReturn(buyerId);
        when(clientManager.search().online(buyer).getGamer()).thenReturn(gamer);
        final Client buyerClient = mock(Client.class);
        when(buyerClient.getGamer()).thenReturn(gamer);
        when(clientManager.search().offline(buyerId))
                .thenAnswer(call -> CompletableFuture.completedFuture(Optional.of(buyerClient)));

        when(repository.claimSale(any(), any())).thenAnswer(call -> CompletableFuture.completedFuture(row.compareAndSet(OPEN, SOLD)));
        when(repository.claimDelivery(any())).thenAnswer(call -> CompletableFuture.completedFuture(deliveredRow.compareAndSet(false, true)));
        when(repository.releaseDelivery(any())).thenAnswer(call -> {
            deliveredRow.set(false);
            return CompletableFuture.completedFuture(null);
        });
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
                if (!proceedsLand) {
                    return CompletableFuture.completedFuture(false);
                }
                proceedsPaidTo.add(target);
                return CompletableFuture.completedFuture(true);
            }
        });

        auction = new Auction(1L, seller, mock(ItemStack.class));
        auction.setSellPrice(100);
        auction.setExpiryTime(System.currentTimeMillis() + 60_000);
        manager.getActiveAuctions().add(auction);
    }

    private static void installServer() {
        if (Bukkit.getServer() != null) {
            return;
        }
        final Server server = mock(Server.class, RETURNS_DEEP_STUBS);
        when(server.getPluginManager()).thenReturn(mock(PluginManager.class));
        try {
            // setServer would boot Paper's build info, which a plugin's test classpath can't
            final Field field = Bukkit.class.getDeclaredField("server");
            field.setAccessible(true);
            field.set(null, server);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** Holds each posting until the test answers it. */
    public static final class ControlledLedger implements Ledger {

        public final List<CompletableFuture<LedgerReceipt>> pending = new CopyOnWriteArrayList<>();

        public void answer(LedgerStatus status) {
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
