package me.mykindos.betterpvp.clans;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.rewards.RewardBox;
import me.mykindos.betterpvp.core.framework.server.events.ServerMessageReceivedEvent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Singleton
@CustomLog
public class ChampionsClansRewardListener implements Listener {

    private final Clans clans;
    private final ClientManager clientManager;
    private final ItemFactory itemFactory;

    @Inject
    ChampionsClansRewardListener(Clans clans, ClientManager clientManager, ItemFactory itemFactory) {
        this.clans = clans;
        this.clientManager = clientManager;
        this.itemFactory = itemFactory;
    }

    @EventHandler
    public void onChampionsClansReward(ServerMessageReceivedEvent event) {
        if (!event.getMessage().getChannel().equalsIgnoreCase("ChampionsWinsReward")) return;
        if (!event.getMessage().getMetadata().containsKey("uuid")) return;

        CompletableFuture.runAsync(() -> {
            final BaseItem baseItem = Objects.requireNonNull(itemFactory.getItemRegistry().getItem("dungeons:dungeon_token"));
            ItemStack itemStack = itemFactory.create(baseItem).createItemStack();

            String uuid = event.getMessage().getMetadata().get("uuid");
            CompletableFuture<Optional<Client>> clientOptionalFuture = clientManager.search().offline(UUID.fromString(uuid));
            clientOptionalFuture.thenAcceptAsync(clientOptional -> {
                if (clientOptional.isPresent()) {
                    Client client = clientOptional.get();
                    RewardBox rewardBox = clientManager.getSqlLayer().getRewardBox(client);
                    rewardBox.getContents().add(itemStack);
                    clientManager.getSqlLayer().updateClientRewards(client, rewardBox);
                }
            }).exceptionally(ex -> {
                log.error("Failed to fetch client for uuid: " + uuid, ex).submit();
                return null;
            });
        }, Bukkit.getScheduler().getMainThreadExecutor(clans)).exceptionally(ex -> {
            log.error("Error while executing champions clans reward listener", ex).submit();
            return null;
        });

    }
}