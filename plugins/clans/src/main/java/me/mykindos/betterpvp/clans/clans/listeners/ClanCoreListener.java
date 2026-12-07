package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.clans.events.ClanSetCoreLocationEvent;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Optional;

/**
 * A clan's core: where it may be set, and keeping pistons, explosions, players and blocks from moving or breaking it.
 */
@CustomLog
@Singleton
public class ClanCoreListener extends ClanListener {

    private final ClanWriter writer;
    private final TypedConfig<ClanEventConfig> clanEventConfig;

    @Inject
    ClanCoreListener(ClanManager clanManager, ClientManager clientManager, ClanWriter writer,
                     TypedConfig<ClanEventConfig> clanEventConfig) {
        super(clanManager, clientManager);
        this.writer = writer;
        this.clanEventConfig = clanEventConfig;
    }

    @EventHandler
    public void onPistonCoreExtend(final BlockPistonExtendEvent event) {
        for (final Block block : event.getBlocks()) {
            if (ClanCore.isCore(block)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onPistonCoreRetract(final BlockPistonRetractEvent event) {
        for (final Block block : event.getBlocks()) {
            if (ClanCore.isCore(block)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onExplodeCore(final BlockExplodeEvent event) {
        for (final Block block : event.blockList()) {
            if (ClanCore.isCore(block)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onCoreInteract(final PlayerInteractEvent event) {
        if (ClanCore.isCore(event.getClickedBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockCore(final BlockPlaceEvent event) {
        if (!event.getBlockReplacedState().getType().isSolid()) {
            return; // Skip non-solids
        }

        if (ClanCore.isCore(event.getBlock().getRelative(BlockFace.DOWN)) || ClanCore.isCore(event.getBlock().getRelative(BlockFace.DOWN, 2))) {
            event.setCancelled(true);
            UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.command.clan.set-core.no-build-on-top");
        }
    }

    @EventHandler
    public void onBreakCore(final BlockBreakEvent event) {
        if (ClanCore.isCore(event.getBlock())) {
            event.setCancelled(true);
            UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.command.clan.set-core.no-break");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClanSetCore(final ClanSetCoreLocationEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Clan clan = event.getClan();
        final Player player = event.getPlayer();

        if (event.getPlayer().getLocation().getY() > clanEventConfig.get().getMaxCoreY()) {
            UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.command.clan.set-core.too-high", Component.text(clanEventConfig.get().getMaxCoreY(), NamedTextColor.YELLOW));
            return;
        }

        if (this.clanManager.getPillageHandler().isBeingPillaged(clan)) {
            UtilMessage.message(player, "clans.prefix", "clans.command.clan.set-core.pillaged");
            return;
        }

        if (!event.isIgnoreClaims()) {
            final Optional<Clan> clanOptional = this.clanManager.getClanByLocation(player.getLocation());
            if (clanOptional.isEmpty() || !clanOptional.get().equals(clan)) {
                UtilMessage.message(player, "clans.prefix", "clans.command.clan.set-core.not-territory");
                return;
            }

        }

        final ClanCore core = clan.getCore();
        Location highest = player.getLocation();

        final Block block = core.getSafest(highest).getBlock();
        if(block.getType() == Material.BEDROCK) {
            UtilMessage.message(player, "clans.prefix", "clans.command.clan.set-core.invalid-location");
            return;
        }

        core.removeBlock(); // Remove old core
        Location coreLocation = block.getLocation().toCenterLocation().setDirection(player.getLocation().getDirection());
        core.setPosition(coreLocation); // Set new core location
        core.placeBlock(); // Place new core

        UtilMessage.message(player, "clans.prefix", "clans.command.clan.set-core.success",
                Component.text(UtilWorld.locationToString(player.getLocation()), NamedTextColor.YELLOW));
        log.info("{} ({}) of {} ({}) set their clan core to {}", player.getName(), player.getUniqueId(), clan.getName(), clan.getName(),
                        UtilWorld.locationToString(player.getLocation(), true)).setAction("CLAN_SETCORE")
                .addClientContext(player).addClanContext(clan).addLocationContext(player.getLocation()).submit();

        clientManager.search().online(player).getStatContainer().incrementStat(ClientStat.CLANS_SET_CORE, 1);

        this.writer.setCore(clan, player.getUniqueId());
    }
}
