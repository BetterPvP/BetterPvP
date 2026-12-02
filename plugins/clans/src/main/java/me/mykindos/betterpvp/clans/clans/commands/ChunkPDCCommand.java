package me.mykindos.betterpvp.clans.clans.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.concurrent.atomic.AtomicInteger;

@Singleton
public class ChunkPDCCommand extends Command {

    private final ClanManager clanManager;

    @Inject
    ChunkPDCCommand(ClanManager clanManager) {
        this.clanManager = clanManager;
    }

    @Override
    public String getName() {
        return "chunkpdc";
    }

    @Override
    public String getDescription() {
        return "clans.command.chunk-p-d-c.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

        AtomicInteger count = new AtomicInteger();
        clanManager.getObjects().values().forEach(clan -> {
            clan.getTerritory().forEach(clanTerritory -> {
                Chunk chunk = clanTerritory.getWorldChunk();
                PersistentDataContainer persistentDataContainer = chunk.getPersistentDataContainer();
                persistentDataContainer.set(ClansNamespacedKeys.CLAN, PersistentDataType.LONG, clan.getId());
                persistentDataContainer.remove(CoreNamespaceKeys.BLOCK_TAG_CONTAINER_KEY);
                count.getAndIncrement();
            });
        });

        UtilMessage.message(player, "clans.prefix", "clans.command.chunk-pdc.success", Component.text(count.get(), NamedTextColor.YELLOW));
    }
}
