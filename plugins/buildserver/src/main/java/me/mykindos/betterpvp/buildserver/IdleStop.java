package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Stops the server when no builder has been on for a while. Runs once a second. Visitors don't keep it on. */
@Singleton
class IdleStop implements Runnable {

    private final BuildServerPlugin plugin;
    private int idleSeconds;

    @Inject
    IdleStop(BuildServerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        if (plugin.getServer().getOnlinePlayers().stream().anyMatch(Builders::isBuilder)) {
            idleSeconds = 0;
            return;
        }
        idleSeconds++;
        final int minutes = plugin.getConfig().getInt("idle-minutes");
        if (idleSeconds >= minutes * 60) {
            plugin.getSLF4JLogger().info("No builder for {} minutes, stopping", minutes);
            plugin.getServer().shutdown();
        }
    }
}
