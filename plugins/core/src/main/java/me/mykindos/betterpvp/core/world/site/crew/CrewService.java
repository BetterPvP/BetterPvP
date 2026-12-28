package me.mykindos.betterpvp.core.world.site.crew;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Who is crewed with whom, and the rules for changing that.
 * <p>
 * Deliberately knows nothing about Bukkit, hulls or clans: it is handed decisions ("this player joins that crew")
 * and answers what the roster becomes. Whether somebody is standing on the ship, and whether they are an ally, is the
 * caller's business — which keeps every membership rule here testable without a server.
 * <p>
 * Crews are keyed by captain, so several can form on one hull at once.
 */
@Singleton
public class CrewService {

    /** Insertion-ordered so the crews forming on a hull are offered in the order they were started. */
    private final Map<UUID, Crew> byCaptain = new LinkedHashMap<>();
    private final Map<UUID, Crew> byPlayer = new LinkedHashMap<>();

    @Inject
    CrewService() {
    }

    /** Makes {@code captain} the captain of a new crew. Whichever crew they were in, they leave it. */
    public @NotNull Crew muster(@NotNull UUID captain, @NotNull String berthId, @NotNull String worldName, int capacity,
                                @NotNull String destination) {
        leave(captain);

        final Crew crew = new Crew(captain, berthId, worldName, capacity, destination);
        byCaptain.put(captain, crew);
        byPlayer.put(captain, crew);
        return crew;
    }

    public @NotNull Optional<Crew> crewOf(@NotNull UUID player) {
        return Optional.ofNullable(byPlayer.get(player));
    }

    public @NotNull Optional<Crew> captainedBy(@NotNull UUID player) {
        return Optional.ofNullable(byCaptain.get(player));
    }

    public boolean isCaptain(@NotNull UUID player) {
        return byCaptain.containsKey(player);
    }

    /** Crews still forming on the ships of one world, in the order they were started. */
    public @NotNull List<Crew> mustering(@NotNull String worldName) {
        return byCaptain.values().stream()
                .filter(crew -> !crew.isSailing() && crew.getWorldName().equals(worldName))
                .toList();
    }

    /**
     * Puts somebody aboard, taking them out of whichever crew they were in.
     *
     * @return {@code false} if the crew has sailed, is full, or has them already
     */
    public boolean join(@NotNull UUID player, @NotNull Crew crew) {
        if (crew.isSailing() || crew.isFull() || crew.has(player)) {
            return false;
        }
        leave(player);
        crew.aboard(player);
        byPlayer.put(player, crew);
        return true;
    }

    /**
     * Puts a member off the ship. The captain cannot be removed this way — {@link #disband(Crew)} is what ends a crew.
     */
    public boolean removeMember(@NotNull Crew crew, @NotNull UUID member) {
        if (crew.getCaptain().equals(member) || !crew.has(member)) {
            return false;
        }
        crew.ashore(member);
        byPlayer.remove(member, crew);
        return true;
    }

    /**
     * A player leaves of their own accord — walking off the hull, or logging out.
     * <p>
     * A captain leaving takes the crew with them: the ship they gathered everyone onto is theirs, and there is no
     * sensible way to choose a successor from people who signed on with them specifically.
     *
     * @return the crew they left, if they were in one
     */
    public @NotNull Optional<Crew> leave(@NotNull UUID player) {
        final Crew crew = byPlayer.get(player);
        if (crew == null) {
            return Optional.empty();
        }

        if (crew.getCaptain().equals(player)) {
            disband(crew);
        } else {
            removeMember(crew, player);
        }
        return Optional.of(crew);
    }

    /** Ends a crew, releasing everyone aboard. */
    public void disband(@NotNull Crew crew) {
        for (UUID member : crew.roster()) {
            byPlayer.remove(member, crew);
        }
        crew.emptied();
        byCaptain.remove(crew.getCaptain(), crew);
    }

    /** Freezes the roster and sends the crew to sea. */
    public void depart(@NotNull Crew crew) {
        crew.setState(CrewState.SAILING);
    }
}
