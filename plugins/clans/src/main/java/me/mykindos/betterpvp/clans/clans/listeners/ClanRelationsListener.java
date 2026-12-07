package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.events.ClanAllianceEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanEnemyEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanNeutralEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanRequestAllianceEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanRequestNeutralEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanRequestTrustEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanTrustEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanUntrustEvent;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;

/**
 * A clan's relations with other clans: alliance, trust, neutrality and enmity, from the request to the change on both
 * sides.
 */
@CustomLog
@Singleton
public class ClanRelationsListener extends ClanListener {

    private final InviteHandler inviteHandler;
    private final ClanWriter writer;

    @Inject
    ClanRelationsListener(ClanManager clanManager, ClientManager clientManager, InviteHandler inviteHandler,
                          ClanWriter writer) {
        super(clanManager, clientManager);
        this.inviteHandler = inviteHandler;
        this.writer = writer;
    }

    @EventHandler
    public void onClanRequestAlliance(final ClanRequestAllianceEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Clan clan = event.getClan();
        final Clan target = event.getTargetClan();

        if (this.inviteHandler.isInvited(target, clan, "Alliance")) {
            UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.command.clan.ally.already-requested", Component.text(target.getName(), NamedTextColor.YELLOW));
            return;
        }

        if (this.inviteHandler.isInvited(clan, target, "Alliance")) {

            UtilServer.callEvent(new ClanAllianceEvent(event.getPlayer(), clan, target));
            return;
        }

        this.inviteHandler.createInvite(clan, target, "Alliance", 10);
        UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.command.clan.ally.success-self", Component.text(target.getName(), NamedTextColor.YELLOW));
        target.getMembers().forEach(member -> {
            Player targetPlayer = Bukkit.getPlayer(member.getUuid());
            if (targetPlayer != null) {
                UtilMessage.message(targetPlayer, "clans.prefix", "clans.command.clan.ally.success-target", Component.text(clan.getName(), NamedTextColor.YELLOW));
            }
        });

        log.info("{} ({}) of {} ({}) requested alliance with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                        clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_ALLIANCE_REQUEST")
                .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();
        this.writer.record(ClanEventEntry.of(ClanEventType.ALLIANCE_REQUEST, clan, event.getPlayer().getUniqueId())
                .toward(target).build());

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClanAlly(final ClanAllianceEvent event) {
        if (event.isCancelled()) {
            return;
        }
        final Clan clan = event.getClan();
        final Clan target = event.getTargetClan();

        this.inviteHandler.removeInvite(clan, target, "Alliance");
        this.inviteHandler.removeInvite(target, clan, "Alliance");

        final ClanAlliance clanAlliance = new ClanAlliance(target, false);
        final ClanAlliance targetAlliance = new ClanAlliance(clan, false);
        clan.getAlliances().add(clanAlliance);
        target.getAlliances().add(targetAlliance);

        clan.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.ally.success-clan", Component.text(target.getName(), NamedTextColor.YELLOW));
            }
        });
        target.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.ally.success-clan", Component.text(clan.getName(), NamedTextColor.YELLOW));
            }
        });

        this.writer.ally(clan, target, event.getPlayer().getUniqueId());

        log.info("{} ({}) of {} ({}) accepted alliance with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                        clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_ALLIANCE_ACCEPT")
                .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();

    }

    @EventHandler
    public void onClanRequestTrust(final ClanRequestTrustEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Clan clan = event.getClan();
        final Clan target = event.getTargetClan();

        if (this.inviteHandler.isInvited(target, clan, "Trust")) {
            UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.command.clan.trust.already-requested", Component.text(target.getName(), NamedTextColor.YELLOW));
            return;
        }

        if (this.inviteHandler.isInvited(clan, target, "Trust")) {

            UtilServer.callEvent(new ClanTrustEvent(event.getPlayer(), clan, target));
            return;
        }

        this.inviteHandler.createInvite(clan, target, "Trust", 10);
        UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.command.clan.trust.success-self", Component.text(target.getName(), NamedTextColor.YELLOW));
        target.getMembers().forEach(member -> {
            Player targetPlayer = Bukkit.getPlayer(member.getUuid());
            if (targetPlayer != null) {
                UtilMessage.message(targetPlayer, "clans.prefix", "clans.command.clan.trust.success-target", Component.text(clan.getName(), NamedTextColor.YELLOW));
            }
        });

        log.info("{} ({}) of {} ({}) requested trust with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                        clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_TRUST_REQUEST")
                .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();
        this.writer.record(ClanEventEntry.of(ClanEventType.TRUST_REQUEST, clan, event.getPlayer().getUniqueId())
                .toward(target).build());

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClanTrust(final ClanTrustEvent event) {
        if (event.isCancelled()) {
            return;
        }
        final Clan clan = event.getClan();
        final Clan target = event.getTargetClan();

        this.inviteHandler.removeInvite(clan, target, "Trust");
        this.inviteHandler.removeInvite(target, clan, "Trust");

        final ClanAlliance clanAlliance = event.getClan().getAlliance(target).orElseThrow();
        final ClanAlliance targetAlliance = event.getTargetClan().getAlliance(clan).orElseThrow();
        clanAlliance.setTrusted(true);
        targetAlliance.setTrusted(true);

        clan.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.trust.success-clan", Component.text(target.getName(), NamedTextColor.YELLOW));
            }
        });
        target.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.trust.success-clan", Component.text(clan.getName(), NamedTextColor.YELLOW));
            }
        });

        this.writer.setTrust(clan, target, true, event.getPlayer().getUniqueId());

        log.info("{} ({}) of {} ({}) accepted trust with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                        clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_TRUST_ACCEPT")
                .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClanUntrust(final ClanUntrustEvent event) {
        if (event.isCancelled()) {
            return;
        }
        final Clan clan = event.getClan();
        final Clan target = event.getTargetClan();

        final ClanAlliance clanAlliance = event.getClan().getAlliance(target).orElseThrow();
        final ClanAlliance targetAlliance = event.getTargetClan().getAlliance(clan).orElseThrow();
        clanAlliance.setTrusted(false);
        targetAlliance.setTrusted(false);

        clan.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.untrust.success-clan", Component.text(target.getName(), NamedTextColor.YELLOW));
            }
        });
        target.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.untrust.success-clan", Component.text(clan.getName(), NamedTextColor.YELLOW));
            }
        });

        this.writer.setTrust(clan, target, false, event.getPlayer().getUniqueId());

        log.info("{} ({}) of {} ({}) removed trust with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                        clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_TRUST_REMOVE")
                .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();

    }

    @EventHandler
    public void onClanRequestNeutral(final ClanRequestNeutralEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Clan clan = event.getClan();
        final Clan target = event.getTargetClan();

        if (clan.isEnemy(target)) {

            if (this.inviteHandler.isInvited(target, clan, "Neutral")) {
                UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.command.clan.neutral.already-requested", Component.text(target.getName(), NamedTextColor.YELLOW));
                return;
            }

            if (this.inviteHandler.isInvited(clan, target, "Neutral")) {

                UtilServer.callEvent(new ClanNeutralEvent(event.getPlayer(), clan, target));
                return;
            }

            this.inviteHandler.createInvite(clan, target, "Neutral", 10);
            UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.command.clan.neutral.success-self", Component.text(target.getName(), NamedTextColor.YELLOW));
            target.getMembers().forEach(member -> {
                Player targetPlayer = Bukkit.getPlayer(member.getUuid());
                if (targetPlayer != null) {
                    UtilMessage.message(targetPlayer, "clans.prefix", "clans.command.clan.neutral.success-target", Component.text(clan.getName(), NamedTextColor.YELLOW));
                }
            });

            log.info("{} ({}) of {} ({}) requested neutral with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                            clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_NEUTRAL_REQUEST")
                    .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();
            this.writer.record(ClanEventEntry.of(ClanEventType.NEUTRAL_REQUEST, clan, event.getPlayer().getUniqueId())
                    .toward(target).build());

        } else {
            UtilServer.callEvent(new ClanNeutralEvent(event.getPlayer(), clan, target));
        }

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClanNeutral(final ClanNeutralEvent event) {
        if (event.isCancelled()) {
            return;
        }
        final Clan clan = event.getClan();
        final Clan target = event.getTargetClan();

        this.inviteHandler.removeInvite(clan, target, "Neutral");
        this.inviteHandler.removeInvite(target, clan, "Neutral");

        if (clan.isAllied(target)) {
            this.removeAlliance(clan, target, event.getPlayer());
            log.info("{} ({}) of {} ({}) removed alliance with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                            clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_ALLIANCE_REMOVE")
                    .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();

        } else if (clan.isEnemy(target)) {
            this.removeEnemy(clan, target, event.getPlayer());
            log.info("{} ({}) of {} ({}) accepted neutral with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                            clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_NEUTRAL_ACCEPT")
                    .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();

        }

        clan.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.neutral.success-clan", Component.text(target.getName(), NamedTextColor.YELLOW));
            }
        });
        target.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.neutral.success-clan", Component.text(clan.getName(), NamedTextColor.YELLOW));
            }
        });

    }

    private void removeAlliance(final Clan clan, final Clan target, final Player player) {
        final ClanAlliance clanAlliance = clan.getAlliance(target).orElseThrow();
        final ClanAlliance targetAlliance = target.getAlliance(clan).orElseThrow();
        this.writer.removeAlliance(clan, target, player.getUniqueId());
        clan.getAlliances().remove(clanAlliance);
        target.getAlliances().remove(targetAlliance);
    }

    private void removeEnemy(final Clan clan, final Clan target, final Player player) {
        final ClanEnemy clanEnemy = clan.getEnemy(target).orElseThrow();
        final ClanEnemy targetEnemy = target.getEnemy(clan).orElseThrow();
        this.writer.removeEnemy(clan, target, player.getUniqueId());
        clan.getEnemies().remove(clanEnemy);
        target.getEnemies().remove(targetEnemy);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClanEnemy(final ClanEnemyEvent event) {
        if (event.isCancelled()) {
            return;
        }
        final Clan clan = event.getClan();
        final Clan target = event.getTargetClan();

        if (clan.isEnemy(target)) {
            return;
        }

        if (clan.isAllied(target)) {
            this.removeAlliance(clan, target, event.getPlayer());
            log.info("{} ({}) of {} ({}) removed alliance with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                            clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_ALLIANCE_REMOVE")
                    .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();

        }

        final ClanEnemy clanEnemy = new ClanEnemy(target, 0);
        final ClanEnemy targetEnemy = new ClanEnemy(clan, 0);

        clan.getEnemies().add(clanEnemy);
        target.getEnemies().add(targetEnemy);

        this.writer.enemy(clan, target, event.getPlayer().getUniqueId());

        clan.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.enemy.success-clan", Component.text(target.getName(), NamedTextColor.YELLOW));
            }
        });
        target.getMembers().forEach(member -> {
            Player p = Bukkit.getPlayer(member.getUuid());
            if (p != null) {
                UtilMessage.message(p, "clans.prefix", "clans.command.clan.enemy.success-clan", Component.text(clan.getName(), NamedTextColor.YELLOW));
            }
        });

        log.info("{} ({}) of {} ({}) enemied with {} ({})", event.getPlayer().getName(), event.getPlayer().getUniqueId(),
                        clan.getName(), clan.getId(), target.getName(), target.getId()).setAction("CLAN_ENEMY")
                .addClientContext(event.getPlayer()).addClanContext(clan).addClanContext(target, true).submit();

    }
}
