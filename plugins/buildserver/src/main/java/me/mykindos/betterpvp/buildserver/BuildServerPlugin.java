package me.mykindos.betterpvp.buildserver;

import org.bukkit.plugin.java.JavaPlugin;

/** Runs the build server, which has none of the other BetterPvP plugins, Core included. */
public class BuildServerPlugin extends JavaPlugin {

    private BuildServerComponent component;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        component = DaggerBuildServerComponent.factory().create(this);
        getServer().getPluginManager().registerEvents(component.arrivals(), this);
        getServer().getPluginManager().registerEvents(component.lifecycle(), this);
        getServer().getScheduler().runTaskTimer(this, component.idleStop(), 20L, 20L);
    }

    @Override
    public void onDisable() {
        if (component != null) {
            component.lifecycle().close();
        }
    }
}
