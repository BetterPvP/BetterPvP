package me.mykindos.betterpvp.core.cutscene;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarker;
import me.mykindos.betterpvp.core.cutscene.camera.CameraMarkers;
import me.mykindos.betterpvp.core.cutscene.camera.Cinematic;
import me.mykindos.betterpvp.core.cutscene.hud.CutsceneHud;
import me.mykindos.betterpvp.core.cutscene.signal.Signal;
import me.mykindos.betterpvp.core.cutscene.skip.CutsceneViewStore;
import me.mykindos.betterpvp.core.cutscene.skip.SkipScope;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import me.mykindos.betterpvp.core.quest.conversation.ConversationOptions;
import me.mykindos.betterpvp.core.quest.primitive.QuestPrimitiveHandlers;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runs cutscenes: starts them, ticks them, gates the player for their duration, and gives the camera back afterwards
 * however the cutscene ends.
 * <p>
 * The gating list is deliberately short. Spectator mode with a spectator target already blocks movement, incoming and
 * outgoing damage, skill activation and block interaction, so this class adds only what spectator does not defend:
 * dismounting the camera, teleporting away from it, and losing the player entirely to a disconnect. A second layer of
 * freezing on top of that would be two gates where the game already has one.
 * <p>
 * The exception is a dialogue line waiting on the viewer - one with responses to pick between, or a last one that
 * only a confirm will close - both of which are pressed on a hotbar spectator does not draw. For exactly as long as
 * one is on screen the viewer is put back into survival and every gate spectator was providing is asserted by hand
 * instead - see {@link #syncResponder}.
 *
 * @see Cutscene
 */
@Singleton
@CustomLog
public class CutsceneManager implements Listener {

    private final Core core;
    private final CutsceneRegistry registry;
    private final CutsceneViewStore views;
    private final ConversationManager conversations;
    private final CutsceneHud hud;
    private final CutsceneCamera camera;
    private final SkipResponder responder;

    private final Map<UUID, CutsceneSession> sessions = new ConcurrentHashMap<>();
    private @Nullable BukkitTask task;

    @Inject
    CutsceneManager(Core core, CutsceneRegistry registry, CameraMarkers markers, CutsceneOriginStore origins,
                    CutsceneViewStore views, ConversationManager conversations, CutsceneHud hud,
                    QuestPrimitiveHandlers handlers) {
        this.core = core;
        this.registry = registry;
        this.views = views;
        this.conversations = conversations;
        this.hud = hud;
        this.camera = new CutsceneCamera(core, markers, origins);
        this.responder = new SkipResponder(conversations);

        // What a console-authored quest or conversation dispatches. The old action.start_cinematic name is still
        // answered so rows published against it keep working; its id now names a cutscene.
        handlers.registerAction("action.start_cutscene", (player, data) -> start(player, data.getString("cutscene")));
        handlers.registerAction("action.start_cinematic", (player, data) -> start(player, data.getString("cinematic")));
        handlers.registerAction("action.begin_cinematic", (player, data) -> registry
                .build(player, data.getString("cutscene"))
                .filter(Cutscene::hasCamera)
                .ifPresent(cutscene -> beginCamera(player, cutscene.getCamera())));

        // The only thing conversations know about cutscenes is that something answers their await keys.
        conversations.setGate((player, key) -> {
            final CutsceneSession session = sessions.get(player.getUniqueId());
            return session != null && !session.getSignals().everFired(Signal.of(key));
        });
    }

    public boolean isWatching(@NotNull Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    public @NotNull Optional<CutsceneSession> session(@NotNull Player player) {
        return Optional.ofNullable(sessions.get(player.getUniqueId()));
    }

    public @NotNull Collection<CutsceneSession> sessions() {
        return sessions.values();
    }

    /** Starts a registered cutscene by id, building it for this viewer. */
    public boolean start(@NotNull Player player, @NotNull String cutsceneId) {
        final Optional<Cutscene> built = registry.build(player, cutsceneId);
        if (built.isEmpty()) {
            log.warn("Tried to play unknown cutscene {}", cutsceneId).submit();
            return false;
        }
        return start(player, built.get());
    }

    /**
     * Starts a cutscene held in hand rather than looked up - the entry point for one built inline by a feature.
     *
     * @return true if it actually started
     */
    public boolean start(@NotNull Player player, @NotNull Cutscene cutscene) {
        if (isWatching(player)) {
            UtilMessage.simpleMessage(player, "Cutscene", "You are already watching something.");
            return false;
        }
        // Starting it would take the camera and then have its own dialogue refused.
        if (cutscene.hasDialogue() && conversations.inConversation(player)) {
            log.warn("Cutscene {} has dialogue, so it can't start while {} is in a conversation", cutscene.getId(),
                    player.getName()).submit();
            return false;
        }

        final CutsceneSession session = new CutsceneSession(player.getUniqueId(), cutscene,
                views.hasSeen(player.getUniqueId(), cutscene.getId()));

        if (cutscene.hasCamera() && !camera.openCamera(player, session, cutscene.getCamera())) {
            return false;
        }

        sessions.put(player.getUniqueId(), session);
        // Blanks the client's view of the inventory for the length of the session. Nothing is moved: see the
        // suppression in ItemPacketRemapper for why that is the whole design.
        player.updateInventory();
        if (cutscene.hasCamera()) {
            hud.attach(player, session);
        }
        if (cutscene.hasDialogue()) {
            // With a camera the player is already gated by spectator and the letterbox owns the screen, so the
            // conversation must not freeze them again, claim the action bar, or draw a second backdrop. Without one
            // there is nothing to composite into, and the conversation presents itself exactly as it always has.
            final boolean started = conversations.start(player, cutscene.getDialogue(),
                    cutscene.hasCamera() ? ConversationOptions.managedByCaller() : ConversationOptions.standalone());
            if (!started) {
                finish(session, false);
                return false;
            }
        }
        ensureTicking();
        return true;
    }

    /**
     * Grows a camera track on a cutscene that did not have one - the "a conversation starts a cinematic" case.
     * <p>
     * The conversation is not ended and not restarted: it carries on from the node it is on while the camera takes
     * over around it. That is only expressible because the two are peers inside one session rather than one owning
     * the other, and it is why a response uses this instead of the old hand-off that closed the dialogue first.
     *
     * @return true if the camera was taken
     */
    public boolean beginCamera(@NotNull Player player, @NotNull Cinematic cinematic) {
        final CutsceneSession session = sessions.get(player.getUniqueId());
        if (session == null || session.hasCamera() || cinematic.isEmpty()) {
            return false;
        }
        if (!camera.openCamera(player, session, cinematic)) {
            return false;
        }
        conversations.manage(player);
        hud.attach(player, session);
        return true;
    }

    /**
     * Jumps a live session straight to a named beat, leaving the current one properly on the way out.
     * <p>
     * Built for authoring rather than for content: re-watching a shot deep in a timeline otherwise costs the whole
     * run-up every time it is adjusted.
     *
     * @return true if the beat existed and the camera moved to it
     */
    public boolean jumpTo(@NotNull Player player, @NotNull String beatId) {
        final CutsceneSession session = sessions.get(player.getUniqueId());
        if (session == null || session.getCamera() == null) {
            return false;
        }
        final int index = session.getCamera().indexOf(beatId);
        if (index < 0) {
            return false;
        }
        session.exitEffects();
        session.enterBeat(index);
        return true;
    }

    /** Ends a cutscene early, restoring the viewer exactly as a natural ending would. */
    public void stop(@NotNull Player player) {
        final CutsceneSession session = sessions.get(player.getUniqueId());
        if (session != null) {
            finish(session, false);
        }
    }

    /**
     * Acts on a skip request, if this player's current beat permits that scope.
     *
     * @return true if something was actually skipped
     */
    public boolean skip(@NotNull Player player, @NotNull SkipScope scope) {
        final CutsceneSession session = sessions.get(player.getUniqueId());
        if (session == null || !session.skipVerdict(scope).isAllowed()) {
            return false;
        }

        // A question the player has been asked is not something a beat skip may answer on their behalf; only skipping
        // the cutscene outright is a clear enough instruction to take an answer for them.
        if (scope == SkipScope.BEAT && conversations.isAwaitingChoice(player)) {
            return false;
        }

        if (scope == SkipScope.CUTSCENE) {
            finish(session, true);
            return true;
        }
        if (!session.advance()) {
            finish(session, true);
        }
        return true;
    }

    /** Drives every live session one tick. Started with the first session and stopped with the last. */
    private void ensureTicking() {
        if (task != null && !task.isCancelled()) {
            return;
        }
        task = new BukkitRunnable() {
            @Override
            public void run() {
                for (CutsceneSession session : List.copyOf(sessions.values())) {
                    tickSession(session);
                }
                if (sessions.isEmpty()) {
                    cancel();
                    task = null;
                }
            }
        }.runTaskTimer(core, 0L, 1L);
    }

    private void tickSession(@NotNull CutsceneSession session) {
        final Player player = session.getPlayer();
        if (player == null) {
            abandon(session);
            return;
        }

        if (session.getDefinition().hasDialogue() && !conversations.inConversation(player)) {
            if (!session.hasCamera()) {
                finish(session, true);
                return;
            }
            // The viewer took a way out of the dialogue, such as declining a tour. That isn't a completed viewing, so
            // it doesn't unlock skipping the next time.
            if (session.isWaitingOnDialogue()) {
                finish(session, false);
                return;
            }
        }

        responder.syncResponder(player, session);
        if (session.hasCamera()) {
            camera.followCamera(player, session);
        }

        final SkipScope requested = responder.readSkipInput(session, player);
        if (requested != null) {
            skip(player, requested);
        }
        if (session.isFinished()) {
            return;
        }
        if (!session.tick()) {
            finish(session, true);
        }
    }

    /** Ends a session and gives the viewer back their body. */
    private void finish(@NotNull CutsceneSession session, boolean completed) {
        if (session.isFinished()) {
            return;
        }
        session.setFinished(true);
        sessions.remove(session.getViewerId());
        session.exitEffects();
        session.emit(Signal.of("cutscene:end"));

        final Player player = session.getPlayer();
        if (player != null) {
            if (session.isResponding()) {
                responder.closeResponder(player, session);
            }
            if (session.getDefinition().hasDialogue() && conversations.inConversation(player)) {
                // Run the rest of the dialogue out rather than dropping it: its responses carry the things the
                // cutscene was there to hand over, and a skip should cost the reading, not the rewards.
                if (completed) {
                    conversations.fastForward(player);
                } else {
                    conversations.end(player);
                }
            }
            hud.detach(player, session);
            player.updateInventory();
            camera.restore(player, session);
            if (completed && session.getDefinition().isRecordView()) {
                views.record(player, session.getCutsceneId());
            }
        }
        session.getCompletion().complete(completed);
    }

    /** Drops a session whose viewer is gone, leaving the durable origin so their next join restores them. */
    private void abandon(@NotNull CutsceneSession session) {
        session.setFinished(true);
        sessions.remove(session.getViewerId());
        session.exitEffects();
        final Player player = session.getPlayer();
        if (player != null) {
            if (session.isResponding()) {
                responder.closeResponder(player, session);
            }
            hud.detach(player, session);
            player.updateInventory();
        }
        final CameraMarker marker = session.getMarker();
        if (marker != null) {
            marker.remove();
        }
        session.getCompletion().complete(false);
    }

    /** @return a future completing when this player's cutscene ends, true only if it ran to its end. */
    public @NotNull CompletableFuture<Boolean> completion(@NotNull Player player) {
        final CutsceneSession session = sessions.get(player.getUniqueId());
        return session == null ? CompletableFuture.completedFuture(false) : session.getCompletion();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        views.load(event.getPlayer().getUniqueId());
        camera.restoreIfStranded(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        views.unload(event.getPlayer().getUniqueId());
        final CutsceneSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null) {
            abandon(session);
        }
    }

    /** Pressing ESC would otherwise drop the viewer out of the camera and leave them floating mid-cutscene. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStopSpectating(PlayerStopSpectatingEntityEvent event) {
        if (isWatching(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    /**
     * Holds the shot while the viewer is out of spectator to answer. Cancelling the move puts them back at the
     * position <em>and</em> the facing they came from, so neither walking nor the mouse moves the camera.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        // PlayerTeleportEvent is a move event, and the moves this class makes itself are not the ones being held.
        if (event instanceof PlayerTeleportEvent) {
            return;
        }
        final CutsceneSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null && session.isResponding()) {
            event.setCancelled(true);
        }
    }

    /** The hotbar is an answer sheet for the length of a question, not an inventory to throw things out of. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        final CutsceneSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null && session.isResponding()) {
            event.setCancelled(true);
        }
    }

    /** Spectator teleports are the client asking to jump to another entity; a cutscene camera is not up for debate. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE && isWatching(event.getPlayer())) {
            event.setCancelled(true);
        }
    }
}
