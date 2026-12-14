package me.mykindos.betterpvp.core.cutscene;

import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.cutscene.camera.Beat;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarker;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.camera.CameraPose;
import me.mykindos.betterpvp.core.cutscene.camera.Cinematic;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Takes a viewer's camera for a cutscene, keeps their body with it, and gives them back where they stood, including
 * after a disconnect left them in spectator.
 */
@CustomLog
final class CutsceneCamera {

    /** How far the viewer's body may drift from the camera before it is pulled along, squared. */
    private static final double FOLLOW_DISTANCE_SQUARED = 64;

    private final Core core;
    private final CameraMarkers markers;
    private final CutsceneOriginStore origins;

    CutsceneCamera(@NotNull Core core, @NotNull CameraMarkers markers, @NotNull CutsceneOriginStore origins) {
        this.core = core;
        this.markers = markers;
        this.origins = origins;
    }

    /**
     * Takes the player's camera for a cutscene's camera track.
     * <p>
     * Every beat's marker is resolved before anything visible happens, and a single missing one refuses the whole
     * cutscene: a camera track that breaks at beat six has already put the player in spectator, and putting them back
     * from there is a worse outcome than never having started.
     *
     * @return true if the camera was taken
     */
    boolean openCamera(@NotNull Player player, @NotNull CutsceneSession session, @NotNull Cinematic cinematic) {
        final World world = player.getWorld();
        final List<CameraPose> poses = new ArrayList<>(cinematic.getBeats().size());
        for (Beat beat : cinematic.getBeats()) {
            final Optional<CameraPose> pose = markers.pose(world, beat.getId());
            if (pose.isEmpty()) {
                log.warn("Cutscene {} wants camera marker '{}', which world '{}' does not declare",
                        session.getCutsceneId(), beat.getId(), world.getName()).submit();
                UtilMessage.simpleMessage(player, "Cutscene", "That cutscene is not set up in this world.");
                return false;
            }
            poses.add(pose.get());
        }

        // Persisted before the game mode changes. Everything after this line is recoverable precisely because it ran.
        origins.put(CutsceneOrigin.capture(player.getUniqueId(), session.getCutsceneId(),
                player.getLocation(), player.getGameMode()));

        // The viewer's own body moves first, and keeps moving for the rest of the cutscene. Spectating an entity
        // changes what the client renders from, not where the player is: leave the body behind and the camera looks
        // out over chunks the server is not streaming to them, which reads as an empty world.
        final Location start = poses.getFirst().toLocation(world);
        player.teleport(start);
        player.setGameMode(GameMode.SPECTATOR);

        final CameraMarker marker = new CameraMarker(core, start);
        session.attachCamera(cinematic, poses, marker);
        session.enterBeat(0);

        // Deferred a tick so the marker's spawn packet has been flushed before the client is told to spectate it.
        UtilServer.runTaskLater(core, () -> {
            if (player.isOnline() && !session.isFinished()) {
                marker.attach(player);
            }
        }, 1L);
        return true;
    }

    /**
     * Keeps the viewer's body with the camera, and keeps them welded to it.
     * <p>
     * Only on drift rather than every tick: a teleport fires a PlayerTeleportEvent through every listener on the
     * server, and twenty a second for the length of a cutscene is a real cost for no gain - the body only has to be
     * close enough that the chunks around the shot are streaming. Re-asserting the target straight afterwards matters
     * because a teleport can drop the client's camera back onto the player themselves.
     */
    void followCamera(@NotNull Player player, @NotNull CutsceneSession session) {
        final CameraMarker marker = session.getMarker();
        if (marker == null || session.isResponding()) {
            // Answering a question: the body is standing in the shot itself, so there is nothing to follow and
            // re-asserting the spectator target would take the hotbar straight back off them.
            return;
        }

        final Location camera = marker.getLocation();
        if (!player.getWorld().equals(camera.getWorld())
                || player.getLocation().distanceSquared(camera) > FOLLOW_DISTANCE_SQUARED) {
            player.teleport(camera);
        }
        marker.reattach(player);
    }

    /** Puts the viewer back where they were and drops the durable record that said where that was. */
    void restore(@NotNull Player player, @NotNull CutsceneSession session) {
        final CameraMarker marker = session.getMarker();
        if (marker == null) {
            return;
        }

        marker.release(player);
        final CutsceneOrigin origin = origins.get(player.getUniqueId()).orElse(null);
        final Location location = origin == null ? null : origin.toLocation();
        if (location != null) {
            player.teleport(location);
        }
        if (origin != null) {
            player.setGameMode(origin.toGameMode());
        }
        origins.remove(player.getUniqueId());
        marker.remove();
    }

    /**
     * Restores a viewer who logged out or crashed mid-cutscene. Runs on join for anyone holding an origin record,
     * whether or not this server process ever knew about their session.
     */
    void restoreIfStranded(@NotNull Player player) {
        final CutsceneOrigin origin = origins.get(player.getUniqueId()).orElse(null);
        if (origin == null) {
            return;
        }

        final Location location = origin.toLocation();
        // Deferred a tick: changing game mode and teleporting inside the join event itself is unreliable.
        UtilServer.runTaskLater(core, () -> {
            player.setSpectatorTarget(null);
            // A disconnect during a response window leaves these on the saved player, unlike the game mode.
            player.setInvisible(false);
            player.setInvulnerable(false);
            player.setGravity(true);
            // Nothing to give back: the cutscene hid the inventory on the client only, so a disconnect through one
            // costs the view and never the items. This just draws the real one again.
            player.updateInventory();
            if (location != null) {
                player.teleport(location);
            }
            player.setGameMode(origin.toGameMode());
            origins.remove(player.getUniqueId());
            log.info("Restored {} after a disconnect during cutscene {}", player.getName(), origin.getCutscene()).submit();
        }, 2L);
    }
}
