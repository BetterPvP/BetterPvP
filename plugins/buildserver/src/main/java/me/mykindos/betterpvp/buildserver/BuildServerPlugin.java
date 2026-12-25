package me.mykindos.betterpvp.buildserver;

import dev.brauw.mapper.Mapper;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import me.mykindos.betterpvp.datapoint.MapperTags;
import me.mykindos.betterpvp.structure.SchematicFormat;
import me.mykindos.betterpvp.structure.StructureFormat;
import org.bukkit.plugin.java.JavaPlugin;

/** Runs the build server, which has none of the other BetterPvP plugins, Core included. */
public class BuildServerPlugin extends JavaPlugin {

    private BuildServerComponent component;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        BuildTranslations.register();
        component = DaggerBuildServerComponent.factory().create(this, createStore(), createAssetStore(), createStructureFormat());
        getServer().getPluginManager().registerEvents(component.arrivals(), this);
        getServer().getPluginManager().registerEvents(component.lifecycle(), this);
        getServer().getPluginManager().registerEvents(component.autosave(), this);
        getServer().getPluginManager().registerEvents(component.command(), this);
        getServer().getPluginManager().registerEvents(component.visits(), this);
        getServer().getPluginManager().registerEvents(component.movement(), this);
        getServer().getPluginManager().registerEvents(component.placedModels(), this);
        getServer().getPluginManager().registerEvents(component.propModels(), this);
        getServer().getPluginManager().registerEvents(component.worldEditEntities(), this);
        component.modMessages().register();
        offerDatapointTags();
        getServer().getScheduler().runTaskTimer(this, component.idleStop(), 20L, 20L);
        final long saveTicks = getConfig().getLong("save-minutes") * 60 * 20;
        getServer().getScheduler().runTaskTimer(this, component.autosave(), saveTicks, saveTicks);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> event.registrar().register(component.command().node()));
    }

    /** Mapper's own editor offers the properties of a datapoint as tags. */
    void offerDatapointTags() {
        MapperTags.register(Mapper.get().getTagRegistry(), component.datapointCatalog().getTypes());
    }

    BuildStore createStore() {
        return new ResticStore("restic");
    }

    AssetStore createAssetStore() {
        return new ResticAssetStore("restic", System.getenv());
    }

    SchematicFormat createStructureFormat() {
        return new StructureFormat();
    }

    @Override
    public void onDisable() {
        if (component != null) {
            component.lifecycle().close();
        }
    }
}
