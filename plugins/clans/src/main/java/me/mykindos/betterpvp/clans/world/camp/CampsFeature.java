package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.camp.protection.CampProtectionListener;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceChestDeposit;
import me.mykindos.betterpvp.clans.world.camp.settler.CampProfessions;
import me.mykindos.betterpvp.clans.world.camp.settler.CampSettlers;
import me.mykindos.betterpvp.clans.world.camp.settler.CampTraits;
import me.mykindos.betterpvp.clans.world.camp.structure.UpgradePieces;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Clan camps: opening and closing them, respawning in them, who may do what there, resource chests, and the upgrade
 * pieces each structure shows.
 */
public final class CampsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Reloadable> reloadables;

    // Professions, traits and settlers exist before any camp opens, so a camp can roll its starting crew
    @Inject
    CampsFeature(Camps camps, CampRespawn campRespawn, CampArrivalNotices campArrivalNotices,
                 CampProtectionListener campProtectionListener, ResourceChestDeposit resourceChestDeposit,
                 UpgradePieces upgradePieces, CampConfig campConfig, CampProfessions professions, CampTraits traits,
                 CampSettlers settlers) {
        this.listeners = List.of(camps, campRespawn, campArrivalNotices, campProtectionListener,
                                 resourceChestDeposit, upgradePieces);
        this.reloadables = List.of(campConfig);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return reloadables;
    }

}
