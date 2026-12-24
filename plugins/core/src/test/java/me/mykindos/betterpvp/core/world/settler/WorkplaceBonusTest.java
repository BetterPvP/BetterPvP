package me.mykindos.betterpvp.core.world.settler;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorkplaceBonusTest {

    private static Settler resident(Roster roster, String workplace) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setAssignment(workplace);
        roster.getSettlers().add(settler);
        return settler;
    }

    @Test
    void ac25_onlyThoseAssignedThereCount() {
        final Roster roster = new Roster();
        final Settler working = resident(roster, "farm");
        resident(roster, "mill");
        resident(roster, null);

        assertEquals(List.of(working), WorkplaceBonus.residents(roster, "farm"));
    }

    @Test
    void ac26_sharesAddUpToTheCap() {
        final Roster roster = new Roster();
        final List<Settler> residents = List.of(resident(roster, "farm"), resident(roster, "farm"));

        assertEquals(0.2, WorkplaceBonus.total(residents, settler -> 0.1, 1), 1e-9);
        assertEquals(0.12, WorkplaceBonus.total(residents, settler -> 0.1, 0.12), 1e-9);
        assertEquals(0, WorkplaceBonus.total(List.of(), settler -> 0.1, 1), 1e-9);
    }
}
