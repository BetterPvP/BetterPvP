package me.mykindos.betterpvp.clans.protocol;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ClanEventFactsTest {

    private static final UUID STEVE = UUID.randomUUID();
    private static final UUID ALEX = UUID.randomUUID();

    @Test
    void aMemberRemovedBySomeoneElseWasKickedAndOtherwiseLeft() {
        final ClanEventFacts kick = ClanEventFacts.of(op(ClanOp.MEMBER_REMOVE).member(ALEX).actor(STEVE).build());
        assertEquals(ClanEventType.KICK, kick.getType());
        assertEquals(STEVE, kick.getActor());
        assertEquals(ALEX, kick.getTargetMember());

        final ClanEventFacts leave = ClanEventFacts.of(op(ClanOp.MEMBER_REMOVE).member(ALEX).actor(ALEX).build());
        assertEquals(ClanEventType.LEAVE, leave.getType());
        assertEquals(ALEX, leave.getActor());
        assertNull(leave.getTargetMember());

        assertEquals(ClanEventType.LEAVE, ClanEventFacts.of(op(ClanOp.MEMBER_REMOVE).member(ALEX).build()).getType());
    }

    @Test
    void whoJoinsOrFoundsAClanActsAndHoldsTheRank() {
        final ClanEventFacts join = ClanEventFacts.of(op(ClanOp.MEMBER_ADD).member(ALEX).rank("RECRUIT").build());
        assertEquals(ClanEventType.JOIN, join.getType());
        assertEquals(ALEX, join.getActor());
        assertEquals(ALEX, join.rankHolder());

        final ClanEventFacts create = ClanEventFacts.of(op(ClanOp.CREATE).name("Wolves").member(STEVE).build());
        assertEquals(STEVE, create.getActor());
        assertEquals(STEVE, create.rankHolder());
    }

    @Test
    void aRankChangeTargetsTheMemberWhoseRankChanged() {
        final ClanEventFacts promote = ClanEventFacts.of(op(ClanOp.MEMBER_PROMOTE).member(ALEX).actor(STEVE).build());
        assertEquals(ClanEventType.PROMOTE, promote.getType());
        assertEquals(ALEX, promote.rankHolder());

        // A transfer the old leader sent without an actor still names them, from the op's value
        final ClanEventFacts transfer = ClanEventFacts.of(op(ClanOp.LEADER_TRANSFER).member(ALEX)
                .value(STEVE.toString()).build());
        assertEquals(ClanEventType.LEADER_TRANSFER, transfer.getType());
        assertEquals(STEVE, transfer.getActor());
        assertEquals(ALEX, transfer.getTargetMember());

        // A value that names no player leaves who handed over unknown
        assertNull(ClanEventFacts.of(op(ClanOp.LEADER_TRANSFER).member(ALEX).value("nobody").build()).getActor());
        assertNull(ClanEventFacts.of(op(ClanOp.LEADER_TRANSFER).member(ALEX).build()).getActor());
        assertNull(ClanEventFacts.of(op(ClanOp.MEMBER_REMOVE).member(ALEX).actor(STEVE).build()).rankHolder());
    }

    @Test
    void relationsNameTheOtherClan() {
        assertEquals(ClanEventType.TRUST_ACCEPT, ClanEventFacts.of(op(ClanOp.TRUST).other(2L).flag(true).build())
                .getType());
        assertEquals(ClanEventType.TRUST_REMOVE, ClanEventFacts.of(op(ClanOp.TRUST).other(2L).flag(false).build())
                .getType());
        final ClanEventFacts ally = ClanEventFacts.of(op(ClanOp.ALLY).other(2L).actor(STEVE).build());
        assertEquals(ClanEventType.ALLIANCE_ACCEPT, ally.getType());
        assertEquals(2L, ally.getTargetClan());
        assertEquals(ClanEventType.NEUTRAL_ACCEPT, ClanEventFacts.of(op(ClanOp.UNENEMY).other(2L).build()).getType());
    }

    @Test
    void territoryEventsKeepTheirChunkAndTheCoreItsLocation() {
        assertEquals("world/ 1/ 2", ClanEventFacts.of(op(ClanOp.CLAIM).value("world/ 1/ 2").build()).getChunk());
        assertEquals("world, 1, 2, 3", ClanEventFacts.of(op(ClanOp.CORE).value("world, 1, 2, 3").build())
                .getLocation());
        assertNull(ClanEventFacts.of(op(ClanOp.CORE).value("").build()).getLocation());
    }

    @Test
    void everyOtherOpThatChangesAClanIsRecordedAsItsEvent() {
        final Map<ClanOp, ClanEventType> recorded = Map.of(
                ClanOp.DISBAND, ClanEventType.DISBAND,
                ClanOp.RENAME, ClanEventType.RENAME,
                ClanOp.MEMBER_DEMOTE, ClanEventType.DEMOTE,
                ClanOp.UNALLY, ClanEventType.ALLIANCE_REMOVE,
                ClanOp.ENEMY, ClanEventType.ENEMY,
                ClanOp.UNCLAIM, ClanEventType.UNCLAIM,
                ClanOp.PILLAGE, ClanEventType.PILLAGE);
        recorded.forEach((op, type) -> {
            final ClanEventFacts facts = ClanEventFacts.of(op(op).actor(STEVE).other(2L).build());
            assertEquals(type, facts.getType(), op.name());
            assertEquals(STEVE, facts.getActor(), op.name());
        });
    }

    @Test
    void opsThatOnlyKeepStateRecordNothing() {
        assertNull(ClanEventFacts.of(op(ClanOp.PROPERTIES).properties(Map.of("POINTS", "1")).build()));
        assertNull(ClanEventFacts.of(op(ClanOp.VAULT).value("vault").build()));
        assertNull(ClanEventFacts.of(op(ClanOp.DOMINANCE).other(2L).value("5").build()));
    }

    private static ClanMutation.ClanMutationBuilder op(ClanOp op) {
        return ClanMutation.builder().op(op).clan(1L);
    }
}
