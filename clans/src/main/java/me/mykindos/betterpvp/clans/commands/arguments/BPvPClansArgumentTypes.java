package me.mykindos.betterpvp.clans.commands.arguments;

import com.google.inject.Singleton;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.commands.arguments.types.ClanNameArgument;
import me.mykindos.betterpvp.clans.commands.arguments.types.InvitablePlayerNameArgument;
import me.mykindos.betterpvp.clans.commands.arguments.types.clan.ClanArgument;
import me.mykindos.betterpvp.clans.commands.arguments.types.member.ClanMemberArgument;
import me.mykindos.betterpvp.clans.commands.arguments.types.member.DemotableMemberArgument;
import me.mykindos.betterpvp.clans.commands.arguments.types.member.LowerRankMemberArgument;
import me.mykindos.betterpvp.clans.commands.arguments.types.member.PromotableMemberArgument;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import org.bukkit.entity.Player;

@Singleton
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BPvPClansArgumentTypes {
    private static final ClanArgument CLAN = (ClanArgument) BPvPArgumentTypes.createArgumentType(Clans.getPlugin(Clans.class), ClanArgument.class);

    private static final ClanNameArgument CLAN_NAME = (ClanNameArgument) BPvPArgumentTypes.createArgumentType(Clans.getPlugin(Clans.class), ClanNameArgument.class);

    private static final ClanMemberArgument CLAN_MEMBER = (ClanMemberArgument) BPvPArgumentTypes.createArgumentType(Clans.getPlugin(Clans.class), ClanMemberArgument.class);
    private static final LowerRankMemberArgument CLAN_MEMBER_LOWER_RANK = (LowerRankMemberArgument) BPvPArgumentTypes.createArgumentType(Clans.getPlugin(Clans.class), LowerRankMemberArgument.class);
    private static final PromotableMemberArgument CLAN_MEMBER_PROMOTABLE = (PromotableMemberArgument) BPvPArgumentTypes.createArgumentType(Clans.getPlugin(Clans.class), PromotableMemberArgument.class);
    private static final DemotableMemberArgument CLAN_MEMBER_DEMOTABLE = (DemotableMemberArgument) BPvPArgumentTypes.createArgumentType(Clans.getPlugin(Clans.class), DemotableMemberArgument.class);

    private static final InvitablePlayerNameArgument INVITABLE_PLAYER = (InvitablePlayerNameArgument) BPvPArgumentTypes.createArgumentType(Clans.getPlugin(Clans.class), InvitablePlayerNameArgument.class);
    /**
     * Prompts the sender with any {@link Clan}. Guarantees a valid return {@link Clan}.
     * <p>Casting class {@link Clan}</p>
     * @return the {@link ClanArgument}
     */
    public static ClanArgument clan() {
        return CLAN;
    }

    /**
     * Shows a prompt message that this is a Clan Name.
     * <p>Enforces that the returned name contains valid characters and is correct length
     * and is not already taken</p>
     * <p>Casting class {@link String}</p>
     * @return the {@link ClanNameArgument}
     */
    public static ClanNameArgument clanName() {
        return CLAN_NAME;
    }

    /**
     * Prompts the sender with the executors {@link ClanMember}. Guarantee that the name is a valid {@link ClanMember} to the {@link CommandSourceStack#getExecutor() executor}
     * <p>Casting class {@link String}</p>
     * @return the {@link ClanMemberArgument}
     */
    public static ClanMemberArgument clanMember() {
        return CLAN_MEMBER;
    }

    /**
     * Prompts the sender with the executors clan members that are lower rank than the executor {@link ClanMember}.
     * Gurantees the {@link ClanMember} is a lower {@link ClanMember.MemberRank} than the {@link CommandSourceStack#getExecutor() executor}
     * <p>Casting class {@link ClanMember}</p>
     * @return the {@link LowerRankMemberArgument}
     */
    public static LowerRankMemberArgument lowerRankClanMember() {
        return CLAN_MEMBER_LOWER_RANK;
    }

    /**
     * Prompts the sender with the executor's clan members that the executor can promote.
     * <p>Uses {@link ClanManager#canPromoteThrow(ClanMember, ClanMember)} to determine if a {@link ClanMember} is promotable</p>
     * <p>Casting class {@link ClanMember}</p>
     * @return the {@link PromotableMemberArgument}
     */
    public static PromotableMemberArgument promotableClanMember() {
        return CLAN_MEMBER_PROMOTABLE;
    }

    /**
     * Prompts the sender with the executors clan members that demotable by the executor {@link ClanMember}. Guaruntees a valid demotable {@link ClanMember}
     * <p>Carries out same logic as {@link LowerRankMemberArgument}, but also removes {@link ClanMember}'s with the {@link ClanMember.MemberRank#RECRUIT} rank</p>
     * <p>Casting class {@link ClanMember}</p>
     * @return the {@link DemotableMemberArgument}
     * @see BPvPClansArgumentTypes#lowerRankClanMember()
     */
    public static DemotableMemberArgument demotableClanMember() {
        return CLAN_MEMBER_DEMOTABLE;
    }

    /**
     * Prompts the sender with all invitable {@link Player Players}. Ensures that the {@link Player} returned is valid
     * <p>Casting class {@link Player}</p>
     * @return the {@link InvitablePlayerNameArgument}
     */
    public static InvitablePlayerNameArgument invitablePlayer() {
        return INVITABLE_PLAYER;
    }




}
