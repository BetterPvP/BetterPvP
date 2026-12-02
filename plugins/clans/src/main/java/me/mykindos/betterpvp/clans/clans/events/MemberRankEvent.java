package me.mykindos.betterpvp.clans.clans.events;

import lombok.Getter;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.events.ClanEvent;
import org.bukkit.entity.Player;

@Getter
public class MemberRankEvent extends ClanEvent<Clan> {

    private final ClanMember clanMember;
    /** Part of the leader handing the clan to {@link #getClanMember()} or giving it up, written as one change. */
    private final boolean leadershipTransfer;

    public MemberRankEvent(Player player, Clan clan, ClanMember clanMember) {
        this(player, clan, clanMember, false);
    }

    public MemberRankEvent(Player player, Clan clan, ClanMember clanMember, boolean leadershipTransfer) {
        super(player, clan);
        this.clanMember = clanMember;
        this.leadershipTransfer = leadershipTransfer;
    }

}
