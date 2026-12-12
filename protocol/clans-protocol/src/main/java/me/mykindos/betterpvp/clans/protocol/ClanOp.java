package me.mykindos.betterpvp.clans.protocol;

/** Every change the Clans service applies. Travels by its name. */
public enum ClanOp {
    CREATE,
    DISBAND,
    RENAME,
    MEMBER_ADD,
    MEMBER_REMOVE,
    /** Raises {@link ClanMutation#getMember()} one rank, refused unless they still hold {@link ClanMutation#getRank()}. */
    MEMBER_PROMOTE,
    /** Lowers {@link ClanMutation#getMember()} one rank, refused unless they still hold {@link ClanMutation#getRank()}. */
    MEMBER_DEMOTE,
    /**
     * Makes {@link ClanMutation#getMember()} the leader and the leader named in {@link ClanMutation#getValue()} an
     * admin, together. Refused unless that one is still the leader and the new one is in the clan.
     */
    LEADER_TRANSFER,
    ALLY,
    UNALLY,
    TRUST,
    ENEMY,
    UNENEMY,
    CAMP_PERMISSION,
    /**
     * Sets the clan properties named in {@link ClanMutation#getProperties()}, then adds {@link ClanMutation#getAmounts()}
     * as {@link #PROPERTIES_ADD} would, so a server's queued property writes for a clan land together.
     */
    PROPERTIES,
    /**
     * Adds each number in {@link ClanMutation#getProperties()} to what is stored for that {@link ClanCounters counter},
     * so changes made on two servers at once both count.
     */
    PROPERTIES_ADD,
    /**
     * Drains the energy of each clan in {@link ClanMutation#getClans()} for the drain period in
     * {@link ClanMutation#getValue()}, once per clan however many servers ask, in one transaction. The reply carries
     * the energy left of each clan this request drained, as {@link ClanDrains} writes it, and so does its
     * {@link ClanChange}. A request that drained none is refused. {@link ClanMutation#getClan()} is unused.
     */
    ENERGY_DRAIN,
    /** Moves the clan core to {@link ClanMutation#getValue()}, or removes it when that is empty. */
    CORE,
    BANNER,
    VAULT,
    MAILBOX,
    /** Claims the chunk named in {@link ClanMutation#getValue()}. */
    CLAIM,
    UNCLAIM,
    /** Sets the clan's dominance over {@link ClanMutation#getOther()} to {@link ClanMutation#getValue()}. */
    DOMINANCE,
    /**
     * The clan killed a member of {@link ClanMutation#getOther()} for {@link ClanMutation#getValue()} dominance. The
     * other clan's dominance over this one falls by that much, and this one's rises by it only when the other's was
     * already none. Both stay between 0 and 100.
     */
    DOMINANCE_KILL,
    /**
     * The clan starts pillaging {@link ClanMutation#getOther()} until the epoch millisecond in
     * {@link ClanMutation#getValue()}. Ends their enmity both ways. Refused while a pillage between them is running, so
     * only one server starts it.
     */
    PILLAGE
}
