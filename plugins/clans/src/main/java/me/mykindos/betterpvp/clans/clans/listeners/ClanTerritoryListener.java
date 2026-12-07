package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.events.ChunkClaimEvent;
import me.mykindos.betterpvp.clans.clans.events.ChunkUnclaimEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanSetCoreLocationEvent;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;

/**
 * Claiming and unclaiming chunks, and keeping a clan from unclaiming the chunk its core stands in.
 */
@CustomLog
@Singleton
public class ClanTerritoryListener extends ClanListener {

    private final WorldBlockHandler blockHandler;
    private final ClanWriter writer;

    @Inject
    ClanTerritoryListener(ClanManager clanManager, ClientManager clientManager, WorldBlockHandler blockHandler,
                          ClanWriter writer) {
        super(clanManager, clientManager);
        this.blockHandler = blockHandler;
        this.writer = writer;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkClaim(final ChunkClaimEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Player player = event.getPlayer();
        final Clan clan = event.getClan();
        final Chunk chunk = event.getChunk();

        final String chunkString = UtilWorld.chunkToFile(chunk);
        clan.getTerritory().add(new ClanTerritory(chunkString));
        this.writer.claim(clan, chunkString, player.getUniqueId());

        // If the clan has no territory, set the core position
        if (clan.getTerritory().size() == 1) {
            UtilServer.callEvent(new ClanSetCoreLocationEvent(player, clan, true));
        }

        final String stringChunk = UtilWorld.chunkToPrettyString(chunk);
        UtilMessage.message(player, "clans.prefix", "clans.command.clan.claim.success-self", Component.text(stringChunk, NamedTextColor.YELLOW));

        clan.getMembers().forEach(member -> {
            if (member.getUuid().equals(player.getUniqueId())) return;
            Player clanPlayer = Bukkit.getPlayer(member.getUuid());
            if (clanPlayer != null) {
                UtilMessage.message(clanPlayer, "clans.prefix", "clans.command.clan.claim.success-clan",
                        Component.text(player.getName(), NamedTextColor.YELLOW),
                        Component.text(stringChunk, NamedTextColor.YELLOW));
            }
        });

        this.blockHandler.outlineChunk(chunk);
        log.info("{} ({}) claimed {} for {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                        stringChunk, clan.getName(), clan.getId())
                .setAction("CLAN_CLAIM").addClientContext(event.getPlayer()).addClanContext(clan)
                .addContext(LogContext.CHUNK, stringChunk).submit();
        clientManager.incrementStat(player, ClientStat.CLANS_CLAIM_TERRITORY, 1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChunkUnclaimCore(final ChunkUnclaimEvent event) {
        final Player player = event.getPlayer();
        final Clan targetClan = event.getClan();
        final Chunk chunk = event.getChunk();
        final boolean selfClan = this.clanManager.getClanByPlayer(player).orElse(null) == targetClan;

        if (targetClan.getCore().getPosition() != null && targetClan.getCore().getPosition().getChunk().equals(chunk)) {
            if (selfClan && targetClan.getTerritory().size() == 1) {
                targetClan.getCore().removeBlock(); // Remove the core block if it exists
                targetClan.getCore().setPosition(null);
                this.writer.setCore(targetClan, player.getUniqueId());
                return; // Allow the core to be unclaimed if it is the only territory and the player is in the clan
            }

            UtilMessage.message(player, "clans.prefix", "clans.command.clan.unclaim.core-fail", Component.text(UtilWorld.chunkToPrettyString(chunk), NamedTextColor.YELLOW));

            if (selfClan) {
                UtilMessage.message(player, "clans.prefix", "clans.command.clan.unclaim.core-self-fail");
            }
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnclaim(final ChunkUnclaimEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Player player = event.getPlayer();
        final Clan targetClan = event.getClan();
        final Chunk chunk = event.getChunk();
        final String chunkString = UtilWorld.chunkToFile(chunk);
        final String chunkToPrettyString = UtilWorld.chunkToPrettyString(chunk);

        UtilMessage.message(player, "clans.prefix", "clans.command.clan.unclaim.success-self", Component.text(chunkToPrettyString, NamedTextColor.YELLOW));

        targetClan.getMembers().forEach(member -> {
            if (member.getUuid().equals(player.getUniqueId())) return;
            Player clanPlayer = Bukkit.getPlayer(member.getUuid());
            if (clanPlayer != null) {
                UtilMessage.message(clanPlayer, "clans.prefix", "clans.command.clan.unclaim.success-clan",
                        Component.text(player.getName(), NamedTextColor.YELLOW),
                        Component.text(chunkToPrettyString, NamedTextColor.YELLOW));
            }
        });
        this.writer.unclaim(targetClan, chunkString, player.getUniqueId());
        targetClan.getTerritory().removeIf(territory -> territory.getChunk().equals(UtilWorld.chunkToFile(chunk)));

        log.info("{} ({}) unclaimed {} from {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                        chunkToPrettyString, targetClan.getName(), targetClan.getId())
                .setAction("CLAN_UNCLAIM").addClientContext(event.getPlayer()).addClanContext(targetClan).
                addContext(LogContext.CHUNK, chunkToPrettyString).submit();

        final StatContainer container = clientManager.search().online(player).getStatContainer();
        if (targetClan.getMemberByUUID(player.getUniqueId()).isEmpty()) {
            container.incrementStat(ClientStat.CLANS_UNCLAIM_OTHER_TERRITORY, 1);
        } else {
            container.incrementStat(ClientStat.CLANS_UNCLAIM_TERRITORY, 1);
        }

    }
}
