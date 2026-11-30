package me.mykindos.betterpvp.core.logging;

import com.google.inject.Singleton;
import lombok.CustomLog;
import lombok.SneakyThrows;
import me.mykindos.betterpvp.core.logging.formatters.ILogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanAcceptAllianceLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanAcceptNeutralLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanAcceptTrustLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanClaimChunkLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanDemoteMemberLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanDestoryCoreLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanEnemyLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanInviteLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanKickMemberLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanPillageLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanPromoteMemberLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanRemoveAllianceLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanRemoveTrustLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanRenameLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanRequestAllianceLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanRequestNeutralLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanRequestTrustLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanSetCoreLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanSetHomeLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.ClanUnclaimChunkLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.CreateClanLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.DisbandClanLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.JoinClanLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.clans.LeaveClanLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.AuctionBuyItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.AuctionCancelItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.AuctionCreateItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.BlockDispenseItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.BuyItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.ClearItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.ContainerBreakLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.ContainerExplodeLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.ContainerStoreItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.DeathItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.DropItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.InventoryMoveItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.InventoryPickupItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.InvseePutItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.InvseeRetrieveItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.ItemDespawnLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.ItemRetrieveLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.LootSpawnItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.PlayerDeathItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.PlayerLoginLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.PlayerLogoutLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.PlayerPickupItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.SellItemLogFormatter;
import me.mykindos.betterpvp.core.logging.formatters.items.SpawnItemLogFormatter;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import net.kyori.adventure.text.Component;

import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Singleton
@CustomLog
public class LoggerFactory {

    /** Every log formatter. {@code LoggerFactoryTest} fails when one is missing. */
    static final List<Class<? extends ILogFormatter>> FORMATTERS = List.of(
            AuctionBuyItemLogFormatter.class,
            AuctionCancelItemLogFormatter.class,
            AuctionCreateItemLogFormatter.class,
            BlockDispenseItemLogFormatter.class,
            BuyItemLogFormatter.class,
            ClanAcceptAllianceLogFormatter.class,
            ClanAcceptNeutralLogFormatter.class,
            ClanAcceptTrustLogFormatter.class,
            ClanClaimChunkLogFormatter.class,
            ClanDemoteMemberLogFormatter.class,
            ClanDestoryCoreLogFormatter.class,
            ClanEnemyLogFormatter.class,
            ClanInviteLogFormatter.class,
            ClanKickMemberLogFormatter.class,
            ClanPillageLogFormatter.class,
            ClanPromoteMemberLogFormatter.class,
            ClanRemoveAllianceLogFormatter.class,
            ClanRemoveTrustLogFormatter.class,
            ClanRenameLogFormatter.class,
            ClanRequestAllianceLogFormatter.class,
            ClanRequestNeutralLogFormatter.class,
            ClanRequestTrustLogFormatter.class,
            ClanSetCoreLogFormatter.class,
            ClanSetHomeLogFormatter.class,
            ClanUnclaimChunkLogFormatter.class,
            ClearItemLogFormatter.class,
            ContainerBreakLogFormatter.class,
            ContainerExplodeLogFormatter.class,
            ContainerStoreItemLogFormatter.class,
            CreateClanLogFormatter.class,
            DeathItemLogFormatter.class,
            DisbandClanLogFormatter.class,
            DropItemLogFormatter.class,
            InventoryMoveItemLogFormatter.class,
            InventoryPickupItemLogFormatter.class,
            InvseePutItemLogFormatter.class,
            InvseeRetrieveItemLogFormatter.class,
            ItemDespawnLogFormatter.class,
            ItemRetrieveLogFormatter.class,
            JoinClanLogFormatter.class,
            LeaveClanLogFormatter.class,
            LootSpawnItemLogFormatter.class,
            PlayerDeathItemLogFormatter.class,
            PlayerLoginLogFormatter.class,
            PlayerLogoutLogFormatter.class,
            PlayerPickupItemLogFormatter.class,
            SellItemLogFormatter.class,
            SpawnItemLogFormatter.class);

    private static final LoggerFactory INSTANCE = new LoggerFactory();

    private final Set<LogAppender> appenders = new HashSet<>();
    private final Set<ILogFormatter> formatters = new HashSet<>();
    private final Queue<PendingLog> logs = new ConcurrentLinkedQueue<>();
    private final ScheduledExecutorService executor = Executors.newScheduledThreadPool(1);

    private LoggerFactory() {
        executor.scheduleAtFixedRate(() -> {
            if (appenders.isEmpty()) return;
            if (logs.isEmpty()) return;


            for (int i = 0; i < 100; i++) {
                PendingLog log = logs.poll();
                if(log == null) continue;
                appenders.forEach(appender -> appender.append(log));
            }


        }, 0, 5, TimeUnit.MILLISECONDS);

        loadFormatters();
    }

    @SneakyThrows
    private void loadFormatters() {
        for (Class<? extends ILogFormatter> clazz : FORMATTERS) {
            formatters.add(clazz.getConstructor().newInstance());
        }

    }

    public static LoggerFactory getInstance() {
        return INSTANCE;
    }

    public void close() {
        executor.shutdown();
    }

    public void addAppender(LogAppender appender) {
        appenders.add(appender);
    }

    public void removeAppender(LogAppender appender) {
        appenders.remove(appender);
    }

    public static CustomLogger createLogger(Class<?> type) {
        return new CustomLogger(type.getSimpleName());
    }

    public void addLog(PendingLog log) {

        logs.add(log);
    }

    public Component formatLog(CachedLog cachedLog) {
        if (cachedLog.getAction() != null && cachedLog.getContext() != null) {
            for (ILogFormatter formatter : formatters) {
                if (formatter.getAction().equals(cachedLog.getAction())) {
                    return formatter.formatLog(cachedLog.getContext());
                }
            }

            log.warn("No formatter found for action: " + cachedLog.getAction()).submit();
        }

        return null;
    }

    public Description getDescription(CachedLog cachedLog, LogRepository logRepository, Windowed previous) {
        if (cachedLog.getAction() != null && cachedLog.getContext() != null) {
            for (ILogFormatter formatter : formatters) {
                if (formatter.getAction().equals(cachedLog.getAction())) {
                    return formatter.getDescription(cachedLog, logRepository, previous);
                }
            }
            throw new NoSuchElementException("No Formatter for " + cachedLog.getAction());
        }

        return null;
    }

}
