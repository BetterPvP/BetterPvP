package me.mykindos.betterpvp.core.logging;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.logging.formatters.ILogFormatter;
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
import me.mykindos.betterpvp.core.logging.item.ItemEventRepository;
import me.mykindos.betterpvp.core.logging.item.ItemTrailStep;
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
import java.util.function.Supplier;

@CustomLog
public class LoggerFactory {

    /** Every log formatter. {@code LoggerFactoryTest} fails when one is missing. */
    static final List<Supplier<ILogFormatter>> FORMATTERS = List.of(
            AuctionBuyItemLogFormatter::new,
            AuctionCancelItemLogFormatter::new,
            AuctionCreateItemLogFormatter::new,
            BlockDispenseItemLogFormatter::new,
            BuyItemLogFormatter::new,
            ClearItemLogFormatter::new,
            ContainerBreakLogFormatter::new,
            ContainerExplodeLogFormatter::new,
            ContainerStoreItemLogFormatter::new,
            DeathItemLogFormatter::new,
            DropItemLogFormatter::new,
            InventoryMoveItemLogFormatter::new,
            InventoryPickupItemLogFormatter::new,
            InvseePutItemLogFormatter::new,
            InvseeRetrieveItemLogFormatter::new,
            ItemDespawnLogFormatter::new,
            ItemRetrieveLogFormatter::new,
            LootSpawnItemLogFormatter::new,
            PlayerDeathItemLogFormatter::new,
            PlayerLoginLogFormatter::new,
            PlayerLogoutLogFormatter::new,
            PlayerPickupItemLogFormatter::new,
            SellItemLogFormatter::new,
            SpawnItemLogFormatter::new);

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

    private void loadFormatters() {
        for (Supplier<ILogFormatter> formatter : FORMATTERS) {
            formatters.add(formatter.get());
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

    public Component formatLog(ItemTrailStep step) {
        if (step.getAction() != null && step.getContext() != null) {
            for (ILogFormatter formatter : formatters) {
                if (formatter.getAction().equals(step.getAction())) {
                    return formatter.formatLog(step.getContext());
                }
            }

            log.warn("No formatter found for action: " + step.getAction()).submit();
        }

        return null;
    }

    public Description getDescription(ItemTrailStep step, ItemEventRepository itemEvents, Windowed previous) {
        if (step.getAction() != null && step.getContext() != null) {
            for (ILogFormatter formatter : formatters) {
                if (formatter.getAction().equals(step.getAction())) {
                    return formatter.getDescription(step, itemEvents, previous);
                }
            }
            throw new NoSuchElementException("No Formatter for " + step.getAction());
        }

        return null;
    }

}
