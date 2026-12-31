package me.mykindos.betterpvp.core.scene.npc;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.scene.SceneObjectInteractEvent;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Lets NPCs speak: at once when a player clicks one, and quietly in the background now and then. The background runs on
 * a timer for each player instead of each NPC, so a crowd isn't louder than a single NPC.
 */
@Singleton
public class NpcVoiceListener implements Listener {

    /** Holding the use button clicks five times a second. */
    private static final int CLICK_GAP_TICKS = 20;
    private static final int MIN_PAUSE_TICKS = 12 * 20;
    private static final int MAX_PAUSE_TICKS = 30 * 20;
    private static final double BACKGROUND_RANGE = 10;

    private final SceneObjectRegistry registry;
    private final SoundManager soundManager;
    private final Map<Player, Integer> nextClick = new WeakHashMap<>();
    private final Map<Player, Integer> nextBackground = new WeakHashMap<>();

    @Inject
    NpcVoiceListener(SceneObjectRegistry registry, SoundManager soundManager) {
        this.registry = registry;
        this.soundManager = soundManager;
    }

    @EventHandler
    public void onInteract(SceneObjectInteractEvent event) {
        final Player player = event.getPlayer();
        final int now = Bukkit.getCurrentTick();
        if (!(event.getSceneObject() instanceof ModeledNPC npc) || npc.getVoice() == null
                || now < nextClick.getOrDefault(player, 0)) {
            return;
        }
        nextClick.put(player, now + CLICK_GAP_TICKS);
        nextBackground.put(player, now + pause());
        npc.getVoice().getClick().play(player, npc.getEntity().getLocation());
    }

    @UpdateEvent(delay = 1000)
    public void speakInBackground() {
        final int now = Bukkit.getCurrentTick();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (now < nextBackground.computeIfAbsent(player, key -> now + pause())) {
                continue;
            }
            nextBackground.put(player, now + pause());
            if (!soundManager.hears(player, SoundCategory.AMBIENT)) {
                continue;
            }
            final List<ModeledNPC> near = near(player);
            if (!near.isEmpty()) {
                final ModeledNPC npc = near.get(ThreadLocalRandom.current().nextInt(near.size()));
                npc.getVoice().getBackground().play(player, npc.getEntity().getLocation());
            }
        }
    }

    private List<ModeledNPC> near(Player player) {
        final Location location = player.getLocation();
        return registry.getObjects(ModeledNPC.class).stream()
                .filter(npc -> npc.getVoice() != null && npc.isInitialized()
                        && npc.getEntity().getWorld().equals(location.getWorld())
                        && npc.getEntity().getLocation().distanceSquared(location) <= BACKGROUND_RANGE * BACKGROUND_RANGE)
                .toList();
    }

    private static int pause() {
        return ThreadLocalRandom.current().nextInt(MIN_PAUSE_TICKS, MAX_PAUSE_TICKS + 1);
    }
}
