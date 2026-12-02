package me.mykindos.betterpvp.clans.protocol;

/**
 * The fields of a {@link ClanTopics#MEMBERSHIP} request and its answer. The realm is the realm name servers are given,
 * and the clan is looked up in that realm's newest season. The answer leaves {@link #CLAN} out for a player in no clan.
 */
public final class ClanMembership {

    public static final String PLAYER = "player";
    public static final String REALM = "realm";
    public static final String CLAN = "clan";

    private ClanMembership() {
    }
}
