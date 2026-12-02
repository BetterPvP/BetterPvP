package me.mykindos.betterpvp.clans.clans.insurance;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.listeners.ClanListener;
import me.mykindos.betterpvp.clans.clans.repository.ClanInsuranceStore;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Container;

import java.util.List;

@Singleton
public class InsuranceListener extends ClanListener {

    private final TypedConfig<InsuranceConfig> insuranceConfig;
    private final ClanInsuranceStore insuranceStore;

    @Inject
    InsuranceListener(ClanManager clanManager, ClientManager clientManager, ClanInsuranceStore insuranceStore,
                      TypedConfig<InsuranceConfig> insuranceConfig) {
        super(clanManager, clientManager);
        this.insuranceConfig = insuranceConfig;
        this.insuranceStore = insuranceStore;
    }

    @UpdateEvent(delay = 38400, isAsync = true)
    public void cleanClanInsurance() {
        if (!insuranceConfig.get().isEnabled()) return;
        long expiryTimeMs = (long) insuranceConfig.get().getDurationHours() * 60 * 60 * 1000;
        clanManager.getObjects().values().forEach(clan -> {
            clan.getInsurance().removeIf(insurance -> UtilTime.elapsed(insurance.getTime(), expiryTimeMs));
        });

        insuranceStore.deleteExpiredInsurance(expiryTimeMs);
    }

    @UpdateEvent
    public void processInsuranceQueue() {
        if (!insuranceConfig.get().isEnabled()) return;
        if (clanManager.getInsuranceQueue().isEmpty()) return;

        for (int i = 0; i < 3; i++) {
            Insurance insurance = clanManager.getInsuranceQueue().poll();
            if (insurance == null) continue;
            if (UtilTime.elapsed(insurance.getTime(), (long) insuranceConfig.get().getDurationHours() * 60 * 60 * 1000)) continue;

            Location blockLocation = insurance.getBlockLocation();

            if (insurance.getInsuranceType() == InsuranceType.PLACE) {
                blockLocation.getBlock().setType(Material.AIR);
            } else {
                if (blockLocation.getBlock().getType() == insurance.getBlockMaterial()) continue;
                if (shouldNotRestoreBlock(insurance.getBlockMaterial())) continue;
                if (blockLocation.getBlock().getState() instanceof Container) continue;

                blockLocation.getBlock().setType(insurance.getBlockMaterial());
                blockLocation.getBlock().setBlockData(Bukkit.createBlockData(insurance.getBlockData()));

            }
        }


    }

    private boolean shouldNotRestoreBlock(Material material) {
        for (String nonRestorable : insuranceConfig.get().getNonRestorableBlocks()) {
            if (material.name().equalsIgnoreCase(nonRestorable)) {
                return true;
            }
        }

        return material.isAir();
    }

}
