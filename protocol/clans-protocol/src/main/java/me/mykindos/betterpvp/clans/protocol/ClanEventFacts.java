package me.mykindos.betterpvp.clans.protocol;

import lombok.Value;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The event an op records: who did it, to whom and to which other clan. Names and ranks are read where it is stored,
 * since only the database has them as they were when the op applied.
 */
@Value
public class ClanEventFacts {

    @NotNull ClanEventType type;
    long clan;
    @Nullable UUID actor;
    @Nullable UUID targetMember;
    @Nullable Long targetClan;
    /** The chunk claimed or unclaimed, as the op names it. */
    @Nullable String chunk;
    /** Where the core was moved to, or null when it was removed. */
    @Nullable String location;

    /** The event {@code mutation} records, or null for an op that only keeps a clan's state, such as its vault. */
    public static @Nullable ClanEventFacts of(@NotNull ClanMutation mutation) {
        final ClanEventType type = typeOf(mutation);
        if (type == null) {
            return null;
        }
        final UUID member = mutation.getMember();
        final UUID actor = switch (type) {
            // Who joins or leaves is the member, whoever sent it, so a player's clans are found by who acted
            case JOIN, LEAVE -> member;
            case CREATE -> mutation.getActor() != null ? mutation.getActor() : member;
            case LEADER_TRANSFER -> mutation.getActor() != null ? mutation.getActor() : formerLeader(mutation);
            default -> mutation.getActor();
        };
        final UUID target = switch (type) {
            case KICK, PROMOTE, DEMOTE, LEADER_TRANSFER -> member;
            default -> null;
        };
        final String value = mutation.getValue();
        return new ClanEventFacts(type, mutation.getClan(), actor, target, mutation.getOther(),
                type == ClanEventType.CLAIM || type == ClanEventType.UNCLAIM ? value : null,
                type == ClanEventType.SETCORE && value != null && !value.isEmpty() ? value : null);
    }

    /** The member whose rank the event names: who founded or joined, or who was promoted, demoted or made leader. */
    public @Nullable UUID rankHolder() {
        return switch (type) {
            case CREATE, JOIN -> actor;
            case PROMOTE, DEMOTE, LEADER_TRANSFER -> targetMember;
            default -> null;
        };
    }

    private static @Nullable ClanEventType typeOf(@NotNull ClanMutation mutation) {
        return switch (mutation.getOp()) {
            case CREATE -> ClanEventType.CREATE;
            case DISBAND -> ClanEventType.DISBAND;
            case RENAME -> ClanEventType.RENAME;
            case MEMBER_ADD -> ClanEventType.JOIN;
            case MEMBER_REMOVE -> mutation.getActor() == null || mutation.getActor().equals(mutation.getMember())
                    ? ClanEventType.LEAVE
                    : ClanEventType.KICK;
            case MEMBER_PROMOTE -> ClanEventType.PROMOTE;
            case MEMBER_DEMOTE -> ClanEventType.DEMOTE;
            case LEADER_TRANSFER -> ClanEventType.LEADER_TRANSFER;
            case ALLY -> ClanEventType.ALLIANCE_ACCEPT;
            case UNALLY -> ClanEventType.ALLIANCE_REMOVE;
            case TRUST -> Boolean.TRUE.equals(mutation.getFlag())
                    ? ClanEventType.TRUST_ACCEPT
                    : ClanEventType.TRUST_REMOVE;
            case ENEMY -> ClanEventType.ENEMY;
            case UNENEMY -> ClanEventType.NEUTRAL_ACCEPT;
            case CORE -> ClanEventType.SETCORE;
            case CLAIM -> ClanEventType.CLAIM;
            case UNCLAIM -> ClanEventType.UNCLAIM;
            case PILLAGE -> ClanEventType.PILLAGE;
            case CAMP_PERMISSION, PROPERTIES, PROPERTIES_ADD, ENERGY_DRAIN, BANNER, VAULT, MAILBOX, DOMINANCE,
                 DOMINANCE_KILL -> null;
        };
    }

    private static @Nullable UUID formerLeader(@NotNull ClanMutation mutation) {
        try {
            return mutation.getValue() == null ? null : UUID.fromString(mutation.getValue());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
