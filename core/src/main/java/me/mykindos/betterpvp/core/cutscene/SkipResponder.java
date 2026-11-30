package me.mykindos.betterpvp.core.cutscene;

import me.mykindos.betterpvp.core.cutscene.camera.CameraMarker;
import me.mykindos.betterpvp.core.cutscene.skip.SkipScope;
import me.mykindos.betterpvp.core.quest.conversation.ConversationManager;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What a viewer can do from inside a cutscene: answer a dialogue line that waits on them, and ask to skip with SNEAK.
 */
final class SkipResponder {

    /** How long SNEAK must be held before it means the whole cutscene rather than the current beat. */
    private static final int SKIP_HOLD_TICKS = 20;

    private final ConversationManager conversations;

    SkipResponder(@NotNull ConversationManager conversations) {
        this.conversations = conversations;
    }

    /**
     * Hands the viewer their body back for exactly as long as a dialogue line is waiting on them, and takes it away
     * again the moment they have answered or closed it.
     * <p>
     * Spectator has no hotbar, which is the surface the response cursor is scrolled and confirmed on, so a line asked
     * mid-cutscene would otherwise be unanswerable - and a terminal line is no different, since the key that closes it
     * is the same key. A line still typing itself out is not waiting on anything and stays in spectator, so survival
     * is held for the window where it buys something and no longer.
     * <p>
     * Everything spectator was doing for free has to be asserted by hand for the width of that window: invisibility so
     * neither the world nor the viewer's own first-person arm shows a body standing in the shot, invulnerability so
     * nothing can reach them, and no gravity so a camera in open air is not somewhere they fall out of. Movement and
     * facing are held by {@link CutsceneManager#onMove}, and the hotbar the survival body brings with it is already empty on the
     * client for the whole session.
     */
    void syncResponder(@NotNull Player player, @NotNull CutsceneSession session) {
        final boolean prompting = session.hasCamera() && conversations.isAwaitingChoice(player);
        if (prompting == session.isResponding()) {
            return;
        }
        if (prompting) {
            openResponder(player, session);
        } else {
            closeResponder(player, session);
        }
    }

    void openResponder(@NotNull Player player, @NotNull CutsceneSession session) {
        final CameraMarker marker = session.getMarker();
        if (marker == null) {
            return;
        }
        session.setResponding(true);
        player.setSpectatorTarget(null);
        player.teleport(marker.getLocation());
        player.setGameMode(GameMode.SURVIVAL);
        player.setInvisible(true);
        player.setInvulnerable(true);
        player.setGravity(false);
    }

    /** Drops the survival window. Puts the camera back only while the cutscene is still running. */
    void closeResponder(@NotNull Player player, @NotNull CutsceneSession session) {
        session.setResponding(false);
        player.setInvisible(false);
        player.setInvulnerable(false);
        player.setGravity(true);

        final CameraMarker marker = session.getMarker();
        if (marker != null && !session.isFinished()) {
            marker.attach(player);
        }
    }

    /**
     * Turns SNEAK into a skip. A tap skips the beat, a hold skips the cutscene - and the hold fires the moment it is
     * long enough rather than on release, so the player is not left wondering whether it took.
     *
     * @return the skip the input asks for this tick, or {@code null} for none
     */
    @Nullable SkipScope readSkipInput(@NotNull CutsceneSession session, @NotNull Player player) {
        if (!player.isSneaking()) {
            final int held = session.getSneakTicks();
            session.setSneakTicks(0);
            return held > 0 && held < SKIP_HOLD_TICKS ? SkipScope.BEAT : null;
        }

        session.setSneakTicks(session.getSneakTicks() + 1);
        return session.getSneakTicks() == SKIP_HOLD_TICKS ? SkipScope.CUTSCENE : null;
    }
}
