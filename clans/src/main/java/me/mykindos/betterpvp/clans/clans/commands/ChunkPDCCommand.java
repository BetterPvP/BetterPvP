package me.mykindos.betterpvp.clans.clans.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.concurrent.atomic.AtomicInteger;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Writes each claimed chunk's clan id into the chunk's persistent data, and clears its block tags.
 */
@Singleton
public class ChunkPDCCommand extends BrigadierCommand {

    private final ClanManager clanManager;

    @Inject
    public ChunkPDCCommand(ClientManager clientManager, ClanManager clanManager) {
        super(clientManager, "chunkpdc", "clans.command.chunk-p-d-c.description");
        this.clanManager = clanManager;
        anySender(this::run);
    }

    private void run(CommandInput input) {
        final AtomicInteger count = new AtomicInteger();
        clanManager.getObjects().values().forEach(clan -> clan.getTerritory().forEach(territory -> {
            final PersistentDataContainer data = territory.getWorldChunk().getPersistentDataContainer();
            data.set(ClansNamespacedKeys.CLAN, PersistentDataType.LONG, clan.getId());
            data.remove(CoreNamespaceKeys.BLOCK_TAG_CONTAINER_KEY);
            count.getAndIncrement();
        }));
        UtilMessage.message(input.sender(), "clans.prefix", "clans.command.chunk-pdc.success",
                Component.text(count.get(), NamedTextColor.YELLOW));
    }
}
