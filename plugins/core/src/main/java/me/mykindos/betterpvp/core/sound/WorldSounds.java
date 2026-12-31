package me.mykindos.betterpvp.core.sound;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.properties.ClientPropertyUpdateEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * What each world sounds like: the tracks and pools that start for a player who enters it, and end when they leave.
 */
@Singleton
public class WorldSounds implements Listener {

    private final SoundManager soundManager;
    private final Map<String, List<Consumer<Player>>> starters = new HashMap<>();
    private final Set<UUID> hearing = new HashSet<>();

    @Inject
    WorldSounds(@NotNull SoundManager soundManager) {
        this.soundManager = soundManager;
    }

    /**
     * Adds sounds to a world until its content is released.
     *
     * @param starter starts the sounds for one player, through {@link SoundManager}
     */
    public void add(@NotNull World world, @NotNull WorldContentScope scope, @NotNull Consumer<Player> starter) {
        starters.computeIfAbsent(world.getName(), name -> new ArrayList<>()).add(starter);
        scope.onRelease(() -> {
            starters.computeIfPresent(world.getName(), (name, left) -> left.remove(starter) && left.isEmpty() ? null : left);
            world.getPlayers().forEach(this::restart);
        });
        world.getPlayers().forEach(this::restart);
    }

    @EventHandler
    public void onJoin(@NotNull ClientJoinEvent event) {
        restart(event.getPlayer());
    }

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        hearing.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onChangedWorld(@NotNull PlayerChangedWorldEvent event) {
        restart(event.getPlayer());
    }

    /** A sound that follows a player ends with their body, so it starts again with the new one. */
    @EventHandler
    public void onRespawn(@NotNull PlayerRespawnEvent event) {
        final Player player = event.getPlayer();
        if (player.getWorld().equals(event.getRespawnLocation().getWorld())) {
            restart(player);
        }
    }

    @EventHandler
    public void onSwitchedOn(@NotNull ClientPropertyUpdateEvent event) {
        final String property = event.getProperty();
        if (!Boolean.TRUE.equals(event.getNewValue()) || !property.equals(ClientProperty.MUSIC_ENABLED.name())
                && !property.equals(ClientProperty.AMBIENT_ENABLED.name())) {
            return;
        }
        final Player player = Bukkit.getPlayer(event.getContainer().getUniqueId());
        if (player != null) {
            restart(player);
        }
    }

    /** The game starts music of its own every few minutes, which would play over ours. */
    @UpdateEvent(delay = 1000)
    public void stopGameMusic() {
        Bukkit.getOnlinePlayers().stream().filter(soundManager::hearsMusic)
                .forEach(player -> player.stopSound(SoundStop.source(Sound.Source.MUSIC)));
    }

    private void restart(@NotNull Player player) {
        final List<Consumer<Player>> here = starters.getOrDefault(player.getWorld().getName(), List.of());
        // A world without sounds may have music from elsewhere, such as a dungeon's, which isn't ours to end
        if (!hearing.remove(player.getUniqueId()) && here.isEmpty()) {
            return;
        }
        soundManager.silence(player);
        if (!here.isEmpty()) {
            hearing.add(player.getUniqueId());
            here.forEach(starter -> starter.accept(player));
        }
    }
}
