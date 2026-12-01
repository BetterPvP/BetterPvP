package me.mykindos.betterpvp.core.framework.adapter;

import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import org.bukkit.Bukkit;

import java.lang.reflect.Modifier;

public final class Adapters {

    private final BPvPPlugin plugin;
    private final RoleGate roleGate;

    public Adapters(BPvPPlugin plugin) {
        this(plugin, RoleGate.current());
    }

    public Adapters(BPvPPlugin plugin, RoleGate roleGate) {
        this.plugin = plugin;
        this.roleGate = roleGate;
    }

    /**
     * Whether a feature class installs here: it is concrete, the plugins it adapts are present and it runs on this
     * server's role.
     */
    public boolean canLoad(Class<?> clazz) {
        return hasDependencies(clazz) && runsOnThisRole(clazz);
    }

    public boolean runsOnThisRole(Class<?> clazz) {
        return roleGate.allows(clazz);
    }

    /**
     * Whether a class is concrete and the plugins it adapts are present, regardless of role.
     */
    public boolean hasDependencies(Class<?> clazz) {
        if (Modifier.isAbstract(clazz.getModifiers()) || Modifier.isInterface(clazz.getModifiers())) {
            return false;
        }

        PluginAdapter[] adapterAnnotation = clazz.getAnnotationsByType(PluginAdapter.class);
        for (PluginAdapter annotation : adapterAnnotation) {
            if (Bukkit.getPluginManager().getPlugin(annotation.value()) == null) {
                return false;
            }
        }

        return true;
    }

}
