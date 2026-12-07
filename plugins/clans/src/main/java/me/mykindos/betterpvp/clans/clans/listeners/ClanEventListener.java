package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanClaimRules;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.clans.core.mailbox.ClanMailbox;
import me.mykindos.betterpvp.clans.clans.core.vault.ClanVault;
import me.mykindos.betterpvp.clans.clans.events.ClanCreateEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanDisbandEvent;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessage;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;

import static net.kyori.adventure.text.event.ClickCallback.UNLIMITED_USES;

/**
 * A clan being created and disbanded, and the clients of an online clan's members loaded when one of them joins.
 */
@CustomLog
@Singleton
public class ClanEventListener extends ClanListener {

    private final TypedConfig<ClanEventConfig> clanEventConfig;

    private final Clans clans;
    private final CommandManager commandManager;
    private final CooldownManager cooldownManager;
    private final OfflineMessagesHandler offlineMessagesHandler;
    private final ClanWriter writer;
    private final ClanClaimRules claims;

    @Inject
    ClanEventListener(final Clans clans, final ClanManager clanManager, final ClientManager clientManager,
                      final CommandManager commandManager, final CooldownManager cooldownManager,
                      final OfflineMessagesHandler offlineMessagesHandler, final ClanWriter writer,
                      final TypedConfig<ClanEventConfig> clanEventConfig, final ClanClaimRules claims) {
        super(clanManager, clientManager);
        this.clans = clans;
        this.commandManager = commandManager;
        this.cooldownManager = cooldownManager;
        this.offlineMessagesHandler = offlineMessagesHandler;
        this.writer = writer;
        this.clanEventConfig = clanEventConfig;
        this.claims = claims;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClanCreate(final ClanCreateEvent event) {

        final Clan clan = event.getClan();
        final ICommand clanCommand = this.commandManager.getCommand("clan").orElseThrow();

        Player player = event.getPlayer();
        for (final ICommand subCommand : clanCommand.getSubCommands()) {

            if (subCommand.getName().equalsIgnoreCase(clan.getName()) || subCommand.getAliases().stream().anyMatch(o -> o.equalsIgnoreCase(clan.getName()))) {
                UtilMessage.message(player, "clans.prefix", "clans.command.clan.create.invalid-name");
                return;
            }
        }

        if (!this.cooldownManager.use(player, "Create Clan", 300, true)) {
            return;
        }

        clan.getMembers().add(new ClanMember(player.getUniqueId(), ClanMember.MemberRank.LEADER, player.getName()));
        player.setMetadata("clan", new FixedMetadataValue(this.clans, clan.getId()));

        this.clanManager.addObject(clan.getId(), clan);
        this.writer.create(clan).thenAccept(created -> {
            if (!created) {
                // Another server took the name first. The writer let the clan go, and the creator can try again.
                UtilServer.runTask(this.clans, () -> {
                    this.cooldownManager.removeCooldown(player, "Create Clan", true);
                    UtilMessage.message(player, "clans.prefix", "clans.command.clan.create.already-exists");
                });
            }
        });
        this.clanManager.getLeaderboard().forceUpdate();

        final ClanEventConfig defaultValues = clanEventConfig.get();
        clan.saveProperty(ClanProperty.TIME_CREATED, System.currentTimeMillis());
        clan.saveProperty(ClanProperty.LAST_LOGIN, System.currentTimeMillis());
        clan.saveProperty(ClanProperty.POINTS, defaultValues.getDefaultPoints());
        clan.saveProperty(ClanProperty.ENERGY, defaultValues.getDefaultEnergy());
        clan.saveProperty(ClanProperty.EXPERIENCE, 0d);
        clan.saveProperty(ClanProperty.BALANCE, 0);
        clan.saveProperty(ClanProperty.NO_DOMINANCE_COOLDOWN, (System.currentTimeMillis() + (3_600_000L * 24)));

        UtilMessage.message(player, "clans.prefix", "clans.command.clan.create.success", Component.text(clan.getName(), NamedTextColor.AQUA));
        log.info("{} ({}) created {} ({})", player.getName(), player.getUniqueId(), clan.getName(), clan.getId())
                .setAction("CLAN_CREATE").addClientContext(player).addClanContext(clan).submit();
        clientManager.incrementStat(player, ClientStat.CLANS_CLAN_CREATE, 1);

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClanDisband(final ClanDisbandEvent event) {

        if (event.isCancelled()) {
            return;
        }

        final Clan clan = event.getClan();

        for (final ClanAlliance alliance : clan.getAlliances()) {
            alliance.getClan().getAlliances().removeIf(ally -> ally.getClan().getName().equalsIgnoreCase(clan.getName()));
        }

        if (clan.getTerritory().isEmpty()) {
            UtilMessage.broadcast("clans.prefix", "clans.command.clan.disband.broadcast", Component.text(clan.getName(), NamedTextColor.YELLOW));
        } else {
            final Chunk chunk = UtilWorld.stringToChunk(clan.getTerritory().get(0).getChunk());
            if (chunk != null) {
                UtilMessage.broadcast("clans.prefix", "clans.command.clan.disband.broadcast-with-location",
                        Component.text(clan.getName(), NamedTextColor.YELLOW),
                        Component.text(chunk.getX() * 16, NamedTextColor.YELLOW),
                        Component.text(chunk.getZ() * 16, NamedTextColor.YELLOW));
            }

        }

        Component enemyDominanceComponent = Component.empty();
        clan.getEnemies().sort(Comparator.comparingDouble(ClanEnemy::getDominance));
        for (final ClanEnemy enemy : clan.getEnemies()) {
            double dominance = enemy.getDominance() - enemy.getClan().getEnemy(clan).orElseThrow().getDominance();
            enemyDominanceComponent = enemyDominanceComponent.append(Component.text(enemy.getClan().getName(), ClanRelation.NEUTRAL.getPrimary()))
                    .appendSpace()
                    .append(Component.text(dominance, dominance > 0 ? NamedTextColor.GREEN : NamedTextColor.RED)).appendSpace();
            enemy.getClan().getEnemies().removeIf(en -> en.getClan().getName().equalsIgnoreCase(clan.getName()));
        }

        Component finalEnemyDominanceComponent = enemyDominanceComponent;
        ClickEvent clickEvent = ClickEvent.callback(audience -> {
                    UtilMessage.message((CommandSender) audience, "clans.prefix", finalEnemyDominanceComponent);
                }, ClickCallback.Options.builder()
                        .uses(UNLIMITED_USES)
                        .build()
        );

        UtilMessage.broadcast(Translations.component("clans.prefix").append(Component.text("> ", NamedTextColor.BLUE)).clickEvent(clickEvent).hoverEvent(HoverEvent.showText(finalEnemyDominanceComponent))
                .append(Translations.component("clans.command.clan.disband.enemies-link",
                        Component.text(clan.getName(), ClanRelation.NEUTRAL.getPrimary()))));

        try {
            ClanCore core = clan.getCore();
            if (core != null && clan.getCore().getPosition() != null) {
                Location dropLocation = clan.getCore().getPosition().clone().add(0, 1, 0);

                ClanMailbox mailbox = core.getMailbox();
                mailbox.getContents().forEach(item -> {
                    dropLocation.getWorld().dropItem(dropLocation, item);
                });
                mailbox.getContents().clear();

                ClanVault vault = core.getVault();
                vault.getContents().values().forEach(item -> {
                    dropLocation.getWorld().dropItem(dropLocation, item);
                });
                vault.getContents().clear();

                clan.getCore().removeBlock(); // Remove the core block if it exists
                clan.getCore().setPosition(null);
            }
        } catch (Exception ex) {
            log.error("Failed to clean up clan core on disband", ex).submit();
        }

        clan.getTerritory().forEach(claims::applyDisbandClaimCooldown);
        if (event.getPlayer() != null) {
            clan.getMembers().forEach(clanMember -> {
                if (!clanMember.isOnline()) {
                    offlineMessagesHandler.sendOfflineMessage(clanMember.getUuid(),
                            OfflineMessage.Action.CLAN_DISBAND,
                            "Your clan <aqua>%s</aqua> was disbanded by <yellow>%s</yellow>.",
                            clan.getName(), event.getPlayer().getName());
                } else {
                    Objects.requireNonNull(clanMember.getPlayer()).closeInventory();
                }
            });
        } else {
            clan.getMembers().forEach(clanMember -> {
                if (!clanMember.isOnline()) {
                    offlineMessagesHandler.sendOfflineMessage(clanMember.getUuid(),
                            OfflineMessage.Action.CLAN_DISBAND,
                            "Your clan <aqua>%s</aqua> was disbanded due to running out of energy.",
                            clan.getName());
                }
            });
        }

        clan.getMembers().clear();
        clan.getTerritory().clear();
        clan.getEnemies().clear();
        clan.getAlliances().clear();

        this.writer.disband(clan, event.getPlayer() == null ? null : event.getPlayer().getUniqueId());
        this.clanManager.getObjects().remove(clan.getId());
        this.clanManager.getLeaderboard().forceUpdate();

        if (event.getPlayer() != null) {
            log.info("{} ({}) disbanded {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(), clan.getName(), clan.getId())
                    .setAction("CLAN_DISBAND").addClientContext(event.getPlayer()).addClanContext(clan).submit();
        } else {
            log.info("System disbanded {} ({}) for running out of energy", clan.getName(), clan.getId())
                    .setAction("CLAN_DISBAND").addClanContext(clan).submit();
        }

        final var memberCache = new ArrayList<>(event.getClan().getMembers());
        memberCache.forEach(member -> {
            final Player player = Bukkit.getPlayer(member.getUuid());
            if (player != null) {
                player.removeMetadata("clan", this.clans);
            }
        });

    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJoinLoadClanClients(PlayerJoinEvent event) {
        clanManager.getClanByPlayer(event.getPlayer()).ifPresent(clan -> {
            for (ClanMember member : clan.getMembers()) {
                clientManager.search().offline(member.getUuid()).thenAcceptAsync(result -> {
                    result.ifPresent(client -> {
                        log.info("Loaded {} ({}) as they are a member of an online clan", client.getName(), client.getUniqueId().toString()).submit();
                    });
                });
            }
        });
    }
}
