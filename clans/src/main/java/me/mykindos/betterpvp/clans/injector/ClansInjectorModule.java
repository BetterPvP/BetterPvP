package me.mykindos.betterpvp.clans.injector;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.alert.ClanAlerts;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanLocks;
import me.mykindos.betterpvp.clans.clans.listeners.ClanEnergyDrain;
import me.mykindos.betterpvp.clans.clans.pillage.PillageHandler;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.writer.ClanBank;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;

public class ClansInjectorModule extends AbstractModule {

    private final Clans plugin;

    public ClansInjectorModule(Clans plugin) {
        this.plugin = plugin;

    }

    @Override
    protected void configure() {
        bind(Clans.class).toInstance(plugin);
    }

    // Dagger builds camps and the clan core, so Guice code gets them from there and never a second copy
    @Provides
    CampPermissions campPermissions() {
        return plugin.getComponent().campPermissions();
    }

    @Provides
    ClanAlerts clanAlerts() {
        return plugin.getComponent().clanAlerts();
    }

    @Provides
    ClanBank clanBank() {
        return plugin.getComponent().clanBank();
    }

    @Provides
    ClanEnergyDrain clanEnergyDrain() {
        return plugin.getComponent().clanEnergyDrain();
    }

    @Provides
    ClanInventories clanInventories() {
        return plugin.getComponent().clanInventories();
    }

    @Provides
    ClanLocks clanLocks() {
        return plugin.getComponent().clanLocks();
    }

    @Provides
    ClanManager clanManager() {
        return plugin.getComponent().clanManager();
    }

    @Provides
    ClanRepository clanRepository() {
        return plugin.getComponent().clanRepository();
    }

    @Provides
    ClanWriter clanWriter() {
        return plugin.getComponent().clanWriter();
    }

    @Provides
    PillageHandler pillageHandler() {
        return plugin.getComponent().pillageHandler();
    }

}
