package me.mykindos.betterpvp.clans.world.camp.settler;

import com.fasterxml.jackson.databind.JsonNode;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampFixtures;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerState;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.storage.SiteRecord;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Camp records written by earlier versions, and what they are read as. */
class SavedCampTest {

    private static final long CLAN = 7;
    private static final UUID HAL = UUID.randomUUID();
    private static final UUID ADA = UUID.randomUUID();
    private static final UUID CY = UUID.randomUUID();
    private static final UUID WORKSHOP = UUID.randomUUID();

    @Test
    void aCampSavedWithWhatSettlersNoLongerHaveLoadsWithoutIt() {
        final Bytes storage = new Bytes();
        storage.write(Camps.keyFor(CLAN), """
                {"wageFund": 900, "wageContributors": ["%1$s"], "wageContributions": {"%1$s": 50}, "wageContributionDay": 3,
                 "feastUntil": 99,
                 "roster": {"payrollAt": 99000, "payrollCarry": 0.4,
                   "settlers": [
                     {"id": "%1$s", "name": "Hal", "state": "STRIKING", "assignment": "job",
                      "profession": "builder", "specialty": "mason",
                      "traits": ["steady_hands", "greedy"], "jobsFinished": 3},
                     {"id": "%2$s", "name": "Ada", "profession": "farmer", "state": "STRIKING", "morale": -60, "unhappySince": 67890,
                      "stateSince": 5},
                     {"id": "%3$s", "name": "Cy", "profession": null}],
                   "departures": [{"name": "Bo", "rarity": "COMMON", "reason": "UNPAID", "at": 5}]},
                 "settlerPermissions": {"MEMBER": ["ASSIGN", "PAY"], "RECRUIT": ["PAY"]},
                 "ledger": [{"at": 1, "member": "%1$s", "memberName": "Steve", "kind": "WAGES", "args": ["250"]}]}
                """.formatted(HAL, ADA, CY).getBytes(StandardCharsets.UTF_8), 0);

        final Camp camp = CampFixtures.campStore(storage).load(CLAN).join();

        final Roster roster = camp.getRoster();
        assertEquals(SettlerState.WORKING, roster.find(HAL).orElseThrow().getState());
        assertEquals(SettlerState.IDLE, roster.find(ADA).orElseThrow().getState());
        assertEquals(SettlerKind.WORKER, roster.find(HAL).orElseThrow().getKind(), "a Builder");
        assertEquals(SettlerKind.RESIDENT, roster.find(ADA).orElseThrow().getKind(), "a Farmer");
        assertEquals(SettlerKind.RESIDENT, roster.find(CY).orElseThrow().getKind(), "no profession");
        assertEquals("Bo", roster.getDepartures().getFirst().getName());
        assertEquals(Map.of(ClanMember.MemberRank.MEMBER, Set.of(SettlerAction.ASSIGN),
                ClanMember.MemberRank.RECRUIT, Set.of()), camp.getSettlerPermissions());
    }

    @Test
    void whatUpgradesAndStagesSavedIsKeptWhenTheCampIsWrittenAgain() throws Exception {
        final String saved = """
                {"nextBoatKind": "RESIDENT", "reservedCandidate": "%1$s", "queuedAction": {"action": "ADVANCE"},
                 "lockboxes": {"%1$s": ["c3RvbmU=", null]}, "ledger": [{"at": 1, "kind": "WAGES", "args": ["250"]}],
                 "permissions": {"MEMBER": ["BUILD", "PICK_UPGRADE", "ADVANCE", "UPGRADE"]}, "allyActions": ["PICK_UPGRADE", "CLAIM"],
                 "holding": {"structures": [{"id": "%2$s", "type": "workshop",
                   "position": {"x": 0, "y": 64, "z": 0}, "condition": "ACTIVE", "stage": 1,
                   "upgrades": {"0": "tool_rack"}, "job": {"kind": "FIT_UPGRADE", "upgrade": "job_board"}}]}}
                """.formatted(ADA, WORKSHOP);

        final Camp camp = SiteStorage.MAPPER.readValue(saved, Camp.class);

        assertEquals(Map.of(ClanMember.MemberRank.MEMBER, Set.of(ConstructionAction.BUILD)), camp.getPermissions());
        assertEquals(Set.of(ConstructionAction.CLAIM), camp.getAllyActions());
        assertNull(camp.getHolding().find(WORKSHOP).orElseThrow().getJob(), "the Workshop is free");

        final JsonNode before = SiteStorage.MAPPER.readTree(saved);
        final JsonNode after = SiteStorage.MAPPER.valueToTree(camp);
        for (String field : List.of("nextBoatKind", "reservedCandidate", "queuedAction", "lockboxes", "ledger")) {
            assertEquals(before.get(field), after.get(field), field);
        }
        final JsonNode workshop = after.at("/holding/structures/0");
        assertEquals(1, workshop.get("stage").asInt());
        assertEquals(before.at("/holding/structures/0/upgrades"), workshop.get("upgrades"));
        assertEquals(before.at("/holding/structures/0/job"), workshop.get("job"));
    }

    @Test
    void settlerPermissionsSurviveARoundTrip() throws Exception {
        final Camp camp = new Camp();
        camp.ownSettlerPermissions(Map.of(ClanMember.MemberRank.MEMBER, Set.of(SettlerAction.HIRE)));

        final Camp read = SiteStorage.MAPPER.readValue(SiteStorage.MAPPER.writeValueAsBytes(camp), Camp.class);

        assertEquals(camp.getSettlerPermissions(), read.getSettlerPermissions());
    }

    /** Keeps records as the bytes {@link SiteStorage#MAPPER} writes. */
    private static final class Bytes implements SiteStorage {

        private final Map<SiteKey, SiteRecord> records = new HashMap<>();

        @Override
        public @NotNull CompletableFuture<Optional<SiteRecord>> read(@NotNull SiteKey key) {
            return CompletableFuture.completedFuture(Optional.ofNullable(records.get(key)));
        }

        @Override
        public @NotNull CompletableFuture<Long> write(@NotNull SiteKey key, byte @NotNull [] data, long version) {
            records.put(key, new SiteRecord(data, version + 1));
            return CompletableFuture.completedFuture(version + 1);
        }

        @Override
        public @NotNull CompletableFuture<Void> delete(@NotNull SiteKey key) {
            records.remove(key);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<Boolean> exists(@NotNull SiteKey key) {
            return CompletableFuture.completedFuture(records.containsKey(key));
        }
    }
}
