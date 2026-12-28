package me.mykindos.betterpvp.clans.world.ship.crew;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.world.sailing.MapPlace;
import me.mykindos.betterpvp.clans.world.sailing.ShipDestinations;
import me.mykindos.betterpvp.clans.world.ship.Berth;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Puts players on a ship's deck, as the captain of a crew or in somebody else's, and takes them off again.
 * <p>
 * Only clanmates and allies of a captain see their crew, so they are the only ones who can join it.
 */
@Singleton
public class Boarding {

    private final CrewService crews;
    private final ShipService ships;
    private final ClanManager clans;
    private final ShipDestinations destinations;

    @Inject
    Boarding(@NotNull CrewService crews, @NotNull ShipService ships, @NotNull ClanManager clans,
             @NotNull ShipDestinations destinations) {
        this.crews = crews;
        this.ships = ships;
        this.clans = clans;
        this.destinations = destinations;
    }

    /** Puts a player on the deck of a ship as the captain of a new crew bound for a place. They leave at the helm. */
    public void takeShip(@NotNull Player player, @NotNull String berthId, @NotNull MapPlace destination) {
        final Optional<Berth> berth = ships.berth(player.getWorld(), berthId).filter(Berth::isCrewable);
        if (berth.isEmpty()) {
            UtilMessage.message(player, "clans.prefix.ship", "clans.ship.none-moored");
            return;
        }
        final Optional<Crew> gathered = crews.captainedBy(player.getUniqueId())
                .filter(crew -> !crew.isSailing() && crew.getBerthId().equals(berth.get().getId())
                        && crew.getWorldName().equals(berth.get().getWorldName()));
        if (gathered.isPresent()) {
            // A captain who picks again changes the course and keeps the crew
            gathered.get().setDestination(destination.id());
            new SoundEffect(Sound.ENTITY_BOAT_PADDLE_WATER, 0.9f, 0.8f).play(player);
            return;
        }
        if (stepAboard(player, berth.get())) {
            crews.muster(player.getUniqueId(), berth.get().getId(), berth.get().getWorldName(),
                    berth.get().getCapacity(), destination.id());
        }
    }

    /** Puts a player on the deck of a crew they were shown. */
    public void join(@NotNull Player player, @NotNull WaitingCrew waiting) {
        final Crew crew = waiting.getCrew();
        final Optional<Berth> berth = ships.berth(player.getWorld(), crew.getBerthId());
        if (berth.isPresent() && stepAboard(player, berth.get()) && crews.join(player.getUniqueId(), crew)) {
            new SoundEffect(Sound.ENTITY_PLAYER_LEVELUP, 1.4f, 0.5f).play(waiting.getCaptain());
        }
    }

    /**
     * The crews of clanmates and allies getting ready to leave from the player's world, the ones they can join first
     * and clanmates before allies.
     */
    public @NotNull List<WaitingCrew> crewsFor(@NotNull Player player) {
        return crews.mustering(player.getWorld().getName()).stream()
                .filter(crew -> !crew.has(player.getUniqueId()))
                .flatMap(crew -> seenBy(player, crew))
                .sorted(Comparator.comparing(WaitingCrew::isJoinable).thenComparing(WaitingCrew::isClanmate).reversed())
                .toList();
    }

    private @NotNull Stream<WaitingCrew> seenBy(@NotNull Player player, @NotNull Crew crew) {
        final Player captain = Bukkit.getPlayer(crew.getCaptain());
        // Staff who are hidden from the player stay hidden here
        if (captain == null || !player.canSee(captain)) {
            return Stream.empty();
        }
        final boolean clanmate = clans.isClanMember(player, captain);
        if (!clanmate && !clans.isAlly(player, captain)) {
            return Stream.empty();
        }
        final MapPlace destination = MapPlace.byId(crew.getDestination());
        return Stream.of(new WaitingCrew(crew, captain, destination, clanmate, destinations.isClouded(player, destination)));
    }

    /** Takes a player out of a crew that hasn't left yet. A captain takes the crew with them. */
    public void leave(@NotNull Player player) {
        final UUID id = player.getUniqueId();
        final Crew crew = crews.crewOf(id).filter(own -> !own.isSailing()).orElse(null);
        if (crew == null) {
            return;
        }
        if (crew.getCaptain().equals(id)) {
            crew.roster().stream().filter(member -> !member.equals(id)).map(Bukkit::getPlayer)
                    .forEach(member -> tellDisbanded(member, player));
            UtilMessage.message(player, "clans.prefix.crew", "clans.crew.captain-left");
        } else {
            UtilMessage.message(player, "clans.prefix.crew", "clans.crew.stepped-ashore");
        }
        crews.leave(id);
        new SoundEffect(Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.9f, 0.6f).play(player);
    }

    private static void tellDisbanded(@NotNull Player member, @NotNull Player captain) {
        UtilMessage.message(member, "clans.prefix.crew", "clans.crew.disbanded", Component.text(captain.getName()));
        new SoundEffect(Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.7f, 0.8f).play(member);
    }

    /**
     * Moves a player to the deck, facing the helm, and out of the crew they were in, before they are in the new one. The move is not async, since a step
     * taken on the way would count as walking off the ship.
     */
    private boolean stepAboard(@NotNull Player player, @NotNull Berth berth) {
        // A ship that is casting off takes its crew with it in a moment
        if (crews.crewOf(player.getUniqueId()).filter(Crew::isSailing).isPresent()) {
            UtilMessage.message(player, "clans.prefix.ship", "clans.ship.already-sailing");
            return false;
        }
        if (!player.teleport(berth.getBoard())) {
            UtilMessage.message(player, "clans.prefix.ship", "clans.map.unreachable");
            return false;
        }
        leave(player);
        new SoundEffect(Sound.ENTITY_BOAT_PADDLE_WATER, 0.9f, 0.8f).play(player);
        return true;
    }
}
