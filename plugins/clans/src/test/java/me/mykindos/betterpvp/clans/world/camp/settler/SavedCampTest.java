package me.mykindos.betterpvp.clans.world.camp.settler;

import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampFixtures;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.upgrade.LedgerEntry;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import me.mykindos.betterpvp.core.world.settler.SettlerLeaveReason;
import me.mykindos.betterpvp.core.world.settler.SettlerState;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.storage.SiteRecord;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Camp records written by earlier versions, and what they are read as. */
class SavedCampTest {

    private static final long CLAN = 7;
    private static final UUID HAL = UUID.randomUUID();
    private static final UUID ADA = UUID.randomUUID();

    @Test
    void aCampSavedWithWagesAndTraitsLoadsWithoutThem() {
        final Bytes storage = new Bytes();
        storage.write(Camps.keyFor(CLAN), """
                {"wageFund": 900, "wageContributors": ["%1$s"], "wageContributions": {"%1$s": 50}, "wageContributionDay": 3,
                 "roster": {"payrollAt": 99000, "payrollCarry": 0.4,
                   "settlers": [
                     {"id": "%1$s", "name": "Hal", "state": "STRIKING", "assignment": "job",
                      "traits": ["steady_hands", "greedy"], "jobsFinished": 3},
                     {"id": "%2$s", "name": "Ada", "state": "STRIKING", "unhappySince": 67890}],
                   "departures": [{"name": "Bo", "rarity": "COMMON", "reason": "UNPAID", "at": 5}]},
                 "settlerPermissions": {"MEMBER": ["ASSIGN", "PAY"], "RECRUIT": ["PAY"]},
                 "ledger": [{"at": 1, "member": "%1$s", "memberName": "Steve", "kind": "WAGES", "args": ["250"]}]}
                """.formatted(HAL, ADA).getBytes(StandardCharsets.UTF_8), 0);

        final Camp camp = CampFixtures.campStore(storage).load(CLAN).join();

        final Roster roster = camp.getRoster();
        assertEquals(SettlerState.WORKING, roster.find(HAL).orElseThrow().getState());
        assertEquals(SettlerState.IDLE, roster.find(ADA).orElseThrow().getState());
        assertEquals(67_890, roster.find(ADA).orElseThrow().getUnhappySince());
        assertEquals(SettlerLeaveReason.UNHAPPY, roster.getDepartures().getFirst().getReason());
        assertEquals(Map.of(ClanMember.MemberRank.MEMBER, Set.of(SettlerAction.ASSIGN),
                ClanMember.MemberRank.RECRUIT, Set.of()), camp.getSettlerPermissions());
        assertEquals(LedgerEntry.Kind.WAGES, camp.getLedger().getFirst().getKind());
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
