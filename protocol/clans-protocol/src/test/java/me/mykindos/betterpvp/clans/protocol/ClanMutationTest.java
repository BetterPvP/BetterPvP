package me.mykindos.betterpvp.clans.protocol;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClanMutationTest {

    @Test
    void aMutationSurvivesTheWire() {
        final ClanMutation mutation = ClanMutation.builder()
                .op(ClanOp.CAMP_PERMISSION)
                .clan(42L)
                .member(UUID.randomUUID())
                .rank("ADMIN")
                .flag(true)
                .scope("RANK_CONSTRUCTION")
                .action("BUILD")
                .actor(UUID.randomUUID())
                .build();

        assertEquals(mutation, ClanMutation.fromPayload(mutation.toPayload()));
    }

    @Test
    void propertiesSurviveTheWire() {
        final ClanMutation mutation = ClanMutation.builder()
                .op(ClanOp.PROPERTIES)
                .clan(42L)
                .properties(Map.of("ENERGY", "1200", "POINTS", "5"))
                .build();

        assertEquals(mutation, ClanMutation.fromPayload(mutation.toPayload()));
    }

    @Test
    void aDrainOfManyClansAndWhatItLeftSurviveTheWire() {
        final ClanMutation mutation = ClanMutation.builder()
                .op(ClanOp.ENERGY_DRAIN)
                .clans(List.of(4L, 9L, 12L))
                .value("77")
                .build();
        assertEquals(mutation, ClanMutation.fromPayload(mutation.toPayload()));

        assertEquals(Map.of(4L, 998, 12L, -3), ClanDrains.decode(ClanDrains.encode(Map.of(4L, 998, 12L, -3))));
        assertEquals(Map.of(), ClanDrains.decode(null));
    }

    @Test
    void unusedFieldsStayOffTheWire() {
        final ClanMutation mutation = ClanMutation.builder().op(ClanOp.DISBAND).clan(7L).build();

        assertEquals(2, mutation.toPayload().size());
        assertNull(ClanMutation.fromPayload(mutation.toPayload()).getOther());
    }

    @Test
    void changesAndRepliesSurviveTheWire() {
        final ClanChange change = new ClanChange(3L, ClanOp.ALLY, List.of(1L, 2L));
        assertEquals(change, ClanChange.fromPayload(change.toPayload()));
        final ClanChange drain = new ClanChange(4L, ClanOp.ENERGY_DRAIN, List.of(1L), ClanDrains.encode(Map.of(1L, 9)));
        assertEquals(drain, ClanChange.fromPayload(drain.toPayload()));

        assertTrue(ClanReply.fromPayload(ClanReply.applied(9L).toPayload()).isApplied());
        final ClanReply refused = ClanReply.fromPayload(ClanReply.refused("taken").toPayload());
        assertFalse(refused.isApplied());
        assertEquals("taken", refused.getError());
    }

    @Test
    void aRequestIdAndAmountsSurviveTheWireApartFromTheSetProperties() {
        final ClanMutation mutation = ClanMutation.builder().op(ClanOp.PROPERTIES).clan(7L).request("r-1")
                .properties(Map.of("POINTS", "4")).amounts(Map.of("POINTS", "2", "ENERGY", "-5")).build();

        final ClanMutation read = ClanMutation.fromPayload(mutation.toPayload());

        assertEquals(mutation, read);
        assertEquals("r-1", read.getRequest());
        assertEquals(Map.of("POINTS", "4"), read.getProperties());
    }

    @Test
    void ranksStepAndStopAtTheEnds() {
        assertEquals("MEMBER", ClanRanks.step("RECRUIT", 1));
        assertEquals("LEADER", ClanRanks.step("LEADER", 1));
        assertEquals("RECRUIT", ClanRanks.step("RECRUIT", -1));
        assertThrows(IllegalArgumentException.class, () -> ClanRanks.step("KING", 1));
    }

    @Test
    void aMutationWithoutItsOpOrClanIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> ClanMutation.fromPayload(Map.of("clan", "1")));
        assertThrows(IllegalArgumentException.class, () -> ClanMutation.fromPayload(Map.of("op", "CREATE")));
    }
}
