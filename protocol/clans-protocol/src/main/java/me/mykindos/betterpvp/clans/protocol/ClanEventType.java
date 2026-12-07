package me.mykindos.betterpvp.clans.protocol;

/**
 * What happened to a clan, as a row of {@code clan_events} names it. The Clans service records the ones its ops make,
 * see {@link ClanEventFacts}, and the clans plugin records invites, requests and destroyed cores, which change nothing
 * stored. Rows copied from the old logs keep their action's name, which may be one this no longer has.
 */
public enum ClanEventType {
    CREATE,
    DISBAND,
    RENAME,
    JOIN,
    LEAVE,
    KICK,
    INVITE,
    PROMOTE,
    DEMOTE,
    LEADER_TRANSFER,
    CLAIM,
    UNCLAIM,
    SETCORE,
    CORE_DESTROY,
    PILLAGE,
    ENEMY,
    ALLIANCE_REQUEST,
    ALLIANCE_ACCEPT,
    ALLIANCE_REMOVE,
    TRUST_REQUEST,
    TRUST_ACCEPT,
    TRUST_REMOVE,
    NEUTRAL_REQUEST,
    NEUTRAL_ACCEPT
}
