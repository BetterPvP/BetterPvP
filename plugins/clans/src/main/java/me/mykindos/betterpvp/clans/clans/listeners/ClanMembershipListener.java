package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRulesConfig;
import me.mykindos.betterpvp.clans.clans.events.ClanInviteMemberEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanKickMemberEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberDemoteEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberJoinClanEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberLeaveClanEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberPromoteEvent;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessage;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.components.clans.data.ClanAlliance;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.Optional;

/**
 * Who is in a clan and at what rank: invites, joining, leaving, kicks, promotions and demotions.
 */
@CustomLog
@Singleton
public class ClanMembershipListener extends ClanListener {

    private final Clans clans;
    private final InviteHandler inviteHandler;
    private final OfflineMessagesHandler offlineMessagesHandler;
    private final ClanWriter writer;
    private final TypedConfig<ClanRulesConfig> clanRulesConfig;

    @Inject
    ClanMembershipListener(ClanManager clanManager, ClientManager clientManager, Clans clans,
                           InviteHandler inviteHandler, OfflineMessagesHandler offlineMessagesHandler,
                           ClanWriter writer, TypedConfig<ClanRulesConfig> clanRulesConfig) {
        super(clanManager, clientManager);
        this.clans = clans;
        this.inviteHandler = inviteHandler;
        this.offlineMessagesHandler = offlineMessagesHandler;
        this.writer = writer;
        this.clanRulesConfig = clanRulesConfig;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClanInviteMember(final ClanInviteMemberEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Clan clan = event.getClan();
        final Player player = event.getPlayer();
        final Player target = event.getTarget();

        UtilMessage.message(player, "clans.prefix", "clans.command.clan.invite.success-self", Component.text(target.getName(), NamedTextColor.YELLOW));

        clan.getMembers().forEach(member -> {
            if (member.getUuid().equals(player.getUniqueId())) return;
            Player clanPlayer = Bukkit.getPlayer(member.getUuid());
            if (clanPlayer != null) {
                UtilMessage.message(clanPlayer, "clans.prefix", "clans.command.clan.invite.success-clan",
                        Component.text(player.getName(), NamedTextColor.YELLOW),
                        Component.text(target.getName(), NamedTextColor.YELLOW));
            }
        });

        UtilMessage.message(target, "clans.prefix", "clans.command.clan.invite.success-target", Component.text(player.getName(), NamedTextColor.YELLOW), Component.text(clan.getName(), NamedTextColor.YELLOW));

        final Component inviteMessage = Translations.component("clans.command.clan.invite.accept-link")
                .clickEvent(ClickEvent.runCommand("/c join " + clan.getName()))
                .append(Translations.component("clans.command.clan.invite.accept-text", Component.text("/c join " + clan.getName(), NamedTextColor.YELLOW)));
        UtilMessage.message(target, "clans.prefix", inviteMessage);

        final Gamer targetGamer = this.clientManager.search().online(target).getGamer();
        this.inviteHandler.createInvite(clan, targetGamer, "Invite", 20);
        log.info("{} ({}) invited {} ({}) to {} ({})", player.getName(), player.getUniqueId(),
                        target.getName(), target.getUniqueId(), clan.getName(), clan.getId()).setAction("CLAN_INVITE")
                .addClientContext(target, true).addClientContext(event.getPlayer()).addClanContext(clan).submit();
        this.writer.record(ClanEventEntry.of(ClanEventType.INVITE, clan, player.getUniqueId())
                .targetMember(target.getUniqueId()).build());

    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoinClanEvent(final MemberJoinClanEvent event) {

        final Clan clan = event.getClan();
        final Player player = event.getPlayer();
        final Client client = this.clientManager.search().online(player);
        final Gamer gamer = client.getGamer();

        if (!client.isAdministrating()) {
            if (!this.inviteHandler.isInvited(gamer, clan, "Invite")) {
                UtilMessage.message(player, "clans.prefix", "clans.command.clan.join.not-invited", Component.text(clan.getName(), NamedTextColor.YELLOW));
                return;
            }

            if (clan.getSquadCount() >= clanRulesConfig.get().getMaxMembers()) {
                UtilMessage.message(player, "clans.prefix", "clans.command.clan.join.limit", Component.text(clan.getName(), NamedTextColor.YELLOW));
                return;
            }

            boolean allySquadCountTooHigh = false;
            for (ClanAlliance clanAlliance : clan.getAlliances()) {
                if (clanAlliance.getClan().getSquadCount() + 1 > clanRulesConfig.get().getMaxMembers()) {
                    UtilMessage.message(player, "clans.prefix", "clans.command.clan.join.ally-limit",
                            Component.text(clan.getName(), NamedTextColor.YELLOW),
                            Component.text(clanAlliance.getClan().getName(), NamedTextColor.YELLOW));

                    clan.getMembers().forEach(member -> {
                        Player clanPlayer = Bukkit.getPlayer(member.getUuid());
                        if (clanPlayer != null) {
                            UtilMessage.message(clanPlayer, "clans.prefix", "clans.command.clan.join.ally-limit-clan",
                                    Component.text(player.getName(), NamedTextColor.YELLOW),
                                    Component.text(clanAlliance.getClan().getName(), NamedTextColor.YELLOW));
                        }
                    });
                    allySquadCountTooHigh = true;
                }
            }

            if(clanManager.getPillageHandler().isBeingPillaged(clan)) {
                UtilMessage.message(player, "clans.prefix", "clans.command.clan.join.pillaged");
                return;
            }

            if (allySquadCountTooHigh) {
                return;
            }
        } else {
            Component notification = Translations.component("clans.command.clan.join.force-mod-notification",
                    Component.text(player.getName(), NamedTextColor.YELLOW),
                    Component.text(clan.getName(), NamedTextColor.YELLOW));
            clientManager.getPlayersOfRank(Rank.TRIAL_MOD).forEach(targetRank -> {
                UtilMessage.message(targetRank, "clans.prefix", notification);
            });
        }

        final ClanMember member = new ClanMember(player.getUniqueId(), client.isAdministrating() ? ClanMember.MemberRank.LEADER : ClanMember.MemberRank.RECRUIT, player.getName());
        clan.getMembers().add(member);
        player.setMetadata("clan", new FixedMetadataValue(this.clans, clan.getId()));

        this.writer.addMember(clan, member);

        this.inviteHandler.removeInvite(clan, gamer, "Invite");
        this.inviteHandler.removeInvite(gamer, clan, "Invite");

        clan.setOnline(true);
        clan.getMembers().forEach(clanMember -> {
            if (clanMember.getUuid().equals(player.getUniqueId())) return;
            Player pMember = Bukkit.getPlayer(clanMember.getUuid());
            if (pMember != null) {
                UtilMessage.message(pMember, "clans.prefix", "clans.command.clan.join.success-clan", Component.text(player.getName(), NamedTextColor.YELLOW));
            }
        });

        UtilMessage.message(player, "clans.prefix", "clans.command.clan.join.success-self", Component.text(clan.getName(), NamedTextColor.YELLOW));

        log.info("{} ({}) joined {} ({})", player.getName(), player.getUniqueId(), clan.getName(), clan.getId()).setAction("CLAN_JOIN")
                .addClientContext(player)
                .addClanContext(clan)
                .submit();

        client.getStatContainer().incrementStat(ClientStat.CLANS_CLAN_JOIN, 1);

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLeaveClanEvent(final MemberLeaveClanEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Player player = event.getPlayer();
        final Clan clan = event.getClan();

        final Optional<ClanMember> memberOptional = clan.getMemberByUUID(player.getUniqueId());
        if (memberOptional.isPresent()) {
            final ClanMember clanMember = memberOptional.get();

            this.writer.removeMember(clan, clanMember, player.getUniqueId());
            clan.getMembers().remove(clanMember);

            UtilMessage.message(player, "clans.prefix", "clans.command.clan.leave.success-self", Component.text(clan.getName(), NamedTextColor.YELLOW));
            player.removeMetadata("clan", this.clans);

            boolean isOnline = false;
            for (final ClanMember member : clan.getMembers()) {
                final Player playerMember = Bukkit.getPlayer(member.getUuid());
                if (playerMember != null) {
                    UtilMessage.message(playerMember, "clans.prefix", "clans.command.clan.leave.success-clan", Component.text(player.getName(), NamedTextColor.YELLOW));
                    isOnline = true;
                }
            }
            clan.setOnline(isOnline);
        }

        log.info("{} ({}) left {} ({})", player.getName(), player.getUniqueId(), clan.getName(), clan.getId())
                .setAction("CLAN_LEAVE").addClientContext(player).addClanContext(clan).submit();

        clientManager.incrementStat(player, ClientStat.CLANS_CLAN_LEAVE, 1);

    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMemberKicked(final ClanKickMemberEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Player player = event.getPlayer();
        final Clan clan = event.getClan();
        final Client target = event.getTarget();

        final Optional<ClanMember> memberOptional = clan.getMemberByUUID(target.getUuid());
        if (memberOptional.isPresent()) {
            final ClanMember clanMember = memberOptional.get();

            this.writer.removeMember(clan, clanMember, player.getUniqueId());
            clan.getMembers().remove(clanMember);

            UtilMessage.message(player, "clans.prefix", "clans.command.clan.kick.success-self", Component.text(target.getName(), NamedTextColor.YELLOW));
            clan.getMembers().forEach(member -> {
                Player clanPlayer = Bukkit.getPlayer(member.getUuid());
                if (clanPlayer != null) {
                    UtilMessage.message(clanPlayer, "clans.prefix", "clans.command.clan.kick.success-clan", Component.text(target.getName(), NamedTextColor.YELLOW));
                }
            });

            final Player targetPlayer = Bukkit.getPlayerExact(target.getName());
            if (targetPlayer != null) {
                UtilMessage.message(targetPlayer, "clans.prefix", "clans.command.clan.kick.success-target", Component.text(clan.getName(), NamedTextColor.YELLOW));
                targetPlayer.closeInventory();
                targetPlayer.removeMetadata("clan", this.clans);

            } else {
                offlineMessagesHandler.sendOfflineMessage(target.getUniqueId(), OfflineMessage.Action.CLAN_KICK, "You were kicked from clan <aqua>%s</aqua>", clan.getName());
            }
        }

        log.info("{} ({}) was kicked by {} ({}) from {} ({})", target.getName(), target.getUuid(),
                        player.getName(), player.getUniqueId(), clan.getName(), clan.getId()).
                setAction("CLAN_KICK").addClientContext(player).addClientContext(target, true).addClanContext(clan).submit();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMemberPromote(final MemberPromoteEvent event) {
        if (event.isCancelled()) {
            return;
        }
        final Player player = event.getPlayer();
        final Clan clan = event.getClan();
        final ClanMember member = event.getClanMember();

        final ClanMember.MemberRank rank = member.getRank();

        member.setRank(ClanMember.MemberRank.getRankByPrivilege(Math.min(ClanMember.MemberRank.LEADER.getPrivilege(), member.getRank().getPrivilege() + 1)));
        if (event.isLeadershipTransfer()) {
            // The leader stepped down just before this, and both are written as one change
            clan.getMemberByUUID(player.getUniqueId())
                    .ifPresent(leader -> this.writer.transferLeadership(clan, leader, member));
        } else {
            this.writer.promote(clan, member, player.getUniqueId());
        }

        this.clientManager.search().offline(member.getUuid()).thenAcceptAsync(result -> {
            result.ifPresent(clientFound -> {
                UtilMessage.message(player, "clans.prefix", "clans.command.clan.promote.success-self",
                        Component.text(clientFound.getName(), NamedTextColor.AQUA),
                        Component.text(member.getRank().getName(), NamedTextColor.YELLOW));

                log.info("{} ({}) was promoted by {} ({}) to {} in {} ({})", clientFound.getName(), member.getUuid(), player.getName(),
                                player.getUniqueId(), member.getRank().getName(), clan.getName(), clan.getId()).setAction("CLAN_PROMOTE")
                        .addClientContext(player).addClientContext(clientFound, true).addClanContext(clan)
                        .addContext(LogContext.CURRENT_CLAN_RANK, rank.getName()).addContext(LogContext.NEW_CLAN_RANK, member.getRank().getName()).submit();

            });
        });

        final Player memberPlayer = Bukkit.getPlayer(member.getUuid());
        if (memberPlayer != null) {
            UtilMessage.message(memberPlayer, "clans.prefix", "clans.command.clan.promote.success-target", Component.text(member.getRank().getName(), NamedTextColor.YELLOW));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMemberDemote(final MemberDemoteEvent event) {
        if (event.isCancelled()) {
            return;
        }

        final Player player = event.getPlayer();
        final Clan clan = event.getClan();
        final ClanMember member = event.getClanMember();

        final ClanMember.MemberRank rank = member.getRank();

        member.setRank(ClanMember.MemberRank.getRankByPrivilege(Math.max(1, member.getRank().getPrivilege() - 1)));
        if (!event.isLeadershipTransfer()) {
            this.writer.demote(clan, member, player.getUniqueId());
        }

        this.clientManager.search().offline(member.getUuid()).thenAcceptAsync(result -> {
            result.ifPresent(clientFound -> {
                UtilMessage.message(player, "clans.prefix", "clans.command.clan.demote.success-self",
                        Component.text(clientFound.getName(), NamedTextColor.AQUA),
                        Component.text(member.getRank().getName(), NamedTextColor.YELLOW));
                log.info("{} ({}) was demoted by {} ({}) to {} in {} ({})", clientFound.getName(), member.getUuid(),
                                player.getName(), player.getUniqueId(), member.getRank().getName(), clan.getName(), clan.getId())
                        .setAction("CLAN_DEMOTE").addClientContext(player).addClientContext(clientFound, true).addClanContext(clan)
                        .addContext(LogContext.CURRENT_CLAN_RANK, rank.getName()).addContext(LogContext.NEW_CLAN_RANK, member.getRank().getName()).submit();

            });
        });

        final Player memberPlayer = Bukkit.getPlayer(member.getUuid());
        if (memberPlayer != null) {
            UtilMessage.message(memberPlayer, "clans.prefix", "clans.command.clan.demote.success-target", Component.text(member.getRank().getName(), NamedTextColor.YELLOW));
        }
    }
}
