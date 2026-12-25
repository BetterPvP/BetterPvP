package me.mykindos.betterpvp.core.world.settler.crew;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobRule;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureType;
import me.mykindos.betterpvp.core.world.construction.StructureUpgrade;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * Jobs are worked by crews of Workers. A job waits until its crew has the minimum number of Workers for the stage it
 * works on, and more or rarer Workers than that make it run faster. Once it has started it never waits for its crew
 * again, and it never runs slower than its listed time, even with nobody left on it.
 */
@Singleton
public class CrewRule implements JobRule {

    public static final String ID = "crew";

    private final SettlerService settlers;
    private final StructureCatalogue catalogue;

    @Inject
    public CrewRule(@NotNull SettlerService settlers, @NotNull StructureCatalogue catalogue) {
        this.settlers = settlers;
        this.catalogue = catalogue;
    }

    @Override
    public @NotNull String id() {
        return ID;
    }

    @Override
    public boolean holds(@NotNull SiteKey site, @NotNull PlacedStructure structure, @NotNull Job job) {
        return crew(site, job).size() < minimum(structure, job);
    }

    @Override
    public boolean holdsOnlyTheStart() {
        return true;
    }

    @Override
    public double rate(@NotNull SiteKey site, @NotNull PlacedStructure structure, @NotNull Job job) {
        return numbers(site).speed(crew(site, job), minimum(structure, job));
    }

    /**
     * How many Workers {@code job} needs to start: those of the stage it takes the structure to, or of the stage whose
     * upgrade it fits, or of the stage the structure stands at for a repair or a move.
     */
    public int minimum(@NotNull PlacedStructure structure, @NotNull Job job) {
        final StructureType type = catalogue.find(structure.getType()).orElse(null);
        if (type == null) {
            return 0;
        }
        final int stage = switch (job.getKind()) {
            case BUILD, ADVANCE -> job.getTargetStage();
            case REPAIR, MOVE -> structure.getStage();
            case FIT_UPGRADE -> Optional.ofNullable(job.getUpgrade()).flatMap(type::upgrade)
                    .map(StructureUpgrade::getStage)
                    .orElse(-1);
        };
        return type.hasStage(stage) ? type.stage(stage).getWorkers() : 0;
    }

    public @NotNull CrewNumbers numbers(@NotNull SiteKey site) {
        return settlers.site(site).map(owner -> owner.crewNumbers(site)).orElse(CrewNumbers.PLAIN);
    }

    /** The settlers on {@code job}'s crew as they are now. Anyone no longer on the roster is left out. */
    public @NotNull List<Settler> crew(@NotNull SiteKey site, @NotNull Job job) {
        final Roster roster = settlers.roster(site).orElse(null);
        if (roster == null) {
            return List.of();
        }
        return job.getStaff().stream()
                .map(roster::find)
                .flatMap(Optional::stream)
                .toList();
    }
}
