package me.mykindos.betterpvp.core.client.rewards;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

import java.util.concurrent.CompletableFuture;

@Singleton
@CustomLog
public class RewardsCommand extends Command {

    private final Core core;
    private final ClientSQLLayer clientSQLLayer;
    private final ItemFactory itemFactory;
    private final ItemTrail itemTrail;
    private final CooldownManager cooldownManager;

    @Inject
    RewardsCommand(Core core, ClientSQLLayer clientSQLLayer, ItemFactory itemFactory, ItemTrail itemTrail,
                   CooldownManager cooldownManager) {
        this.core = core;
        this.clientSQLLayer = clientSQLLayer;
        this.itemFactory = itemFactory;
        this.itemTrail = itemTrail;
        this.cooldownManager = cooldownManager;
        this.aliases.add("inventory");
    }

    @Override
    public String getName() {
        return "rewards";
    }

    @Override
    public String getDescription() {
        return "core.command.rewards.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (cooldownManager.use(player, "Inventory", 1, false, false)) {
            CompletableFuture.runAsync(() -> {
                RewardBox rewardBox = clientSQLLayer.getRewardBox(client);

                if(rewardBox.getContents().isEmpty()) {
                    UtilMessage.message(player, "core.prefix.inventory", "core.command.rewards.none");
                    return;
                }

                UtilServer.runTask(core, () -> {
                    new GuiRewardBox(rewardBox, itemFactory, itemTrail, null).show(player).addCloseHandler(() -> {
                        clientSQLLayer.updateClientRewards(client, rewardBox)
                                .whenComplete((unused, throwable) -> {
                                    if (throwable != null) {
                                        log.error("Failed to update client rewards for {}", client.getName(), throwable)
                                                .submit();
                                        return;
                                    }

                                    rewardBox.setLocked(false);
                                });
                    });
                });
            }).exceptionally(ex -> {
                log.error("Error while opening rewards menu for " + player.getName(), ex).submit();
                return null;
            });
        } else {
            UtilMessage.message(player, "core.prefix.inventory", "core.command.rewards.cooldown");
        }
    }
}