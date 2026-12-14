package me.mykindos.betterpvp.core.energy;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.events.DegenerateEnergyEvent;
import me.mykindos.betterpvp.core.energy.events.EnergyEvent;
import me.mykindos.betterpvp.core.energy.events.RegenerateEnergyEvent;
import me.mykindos.betterpvp.core.energy.events.UpdateMaxEnergyEvent;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.GameMode;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Singleton
public class EnergyService {

    private final Core plugin;
    private final TypedConfig<EnergyConfig> energyConfig;

    @Getter
    private final Map<UUID, Energy> energyMap = new ConcurrentHashMap<>();
    private final CooldownManager cooldownManager;

    @Inject
    EnergyService(Core plugin, CooldownManager cooldownManager, TypedConfig<EnergyConfig> energyConfig) {
        this.plugin = plugin;
        this.energyConfig = energyConfig;
        this.cooldownManager = cooldownManager;
    }

    public Energy getEnergyObject(UUID id) {
        addToMap(id);
        return energyMap.get(id);
    }

    public double getEnergy(UUID id) {
        addToMap(id);
        return energyMap.get(id).getCurrent();
    }

    public void setEnergy(UUID id, double energy) {
        addToMap(id);
        energyMap.get(id).setCurrent(energy);
    }

    public void addEnergyCooldown(Player player) {
        getEnergyObject(player.getUniqueId()).setLastUse(System.currentTimeMillis());
    }

    public boolean isOnRegenCooldown(Player player) {
        long lastUsed = getEnergyObject(player.getUniqueId()).getLastUse();
        return !UtilTime.elapsed(lastUsed, (long) (energyConfig.get().getConsumptionRegenDelay() * 1000L));
    }

    public void reduceEnergy(UUID id, double energy) {
        getEnergyObject(id).reduceEnergy(energy);
    }

    public void addEnergy(UUID id, double energy) {
        getEnergyObject(id).addEnergy(energy);
    }

    public double getMax(UUID id) {
        addToMap(id);
        return energyMap.get(id).getMax();
    }

    /**
     * Attempts to use the specified amount of energy for the player. If the player does not have enough energy, it will return false and optionally inform the player.
     * @param player the player using the energy
     * @param ability the name of the ability being used (for messaging purposes)
     * @param amount the amount of energy to use
     * @param inform whether to inform the player if they do not have enough energy
     * @return {@code true} if the energy was successfully used, {@code false} if the player did not have enough energy
     */
    public boolean use(Player player, String ability, double amount, boolean inform) {
        if (player.isOp() && player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }

        final Energy energy = getEnergyObject(player.getUniqueId());
        if (amount > energy.getCurrent()) {
            if (inform && this.cooldownManager.use(player, ability + "_no_energy", 0.5, false)) {
                UtilMessage.message(player, "core.prefix.energy", "core.energy.exhausted",
                        Component.text(ability, NamedTextColor.GREEN));
                player.getWorld().playEffect(player.getLocation(), Effect.SMOKE_SHOOT, BlockFace.UP);
            }

            return false;
        }

        degenerateEnergy(player, amount, EnergyEvent.Cause.USE);

        return true;
    }

    public void regenerateEnergy(Player player, double energy, EnergyEvent.Cause cause) {
        RegenerateEnergyEvent regenerateEnergyEvent = new RegenerateEnergyEvent(player, energy, cause);
        if (!regenerateEnergyEvent.callEvent()) return;

        addEnergy(player.getUniqueId(), energy);
    }

    public void degenerateEnergy(Player player, double energy, EnergyEvent.Cause cause) {
        DegenerateEnergyEvent degenerateEnergyEvent = new DegenerateEnergyEvent(player, energy, cause);
        if (!degenerateEnergyEvent.callEvent()) return;
        reduceEnergy(player.getUniqueId(), degenerateEnergyEvent.getEnergy());
    }

    public void tick() {
        Iterator<Map.Entry<UUID, Energy>> iterator = energyMap.entrySet().iterator();
        while (iterator.hasNext()) {
            final Map.Entry<UUID, Energy> entry = iterator.next();
            final Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                iterator.remove();
                continue;
            }
            final Energy energy = entry.getValue();

            if(energy.getCurrent() == energy.getMax()) {
                continue;
            }

            if (player.isDead()) {
                continue;
            }

            final EnergyConfig settings = energyConfig.get();
            double regen = settings.getEnergyPerSecond();

            if (settings.isNerfEnergyRegen()) {
                if (player.isSprinting() || Footing.isInLiquid(player) || player.isGliding()) {
                    regen = settings.getNerfedEnergyPerSecond();
                }
            }
            regen = regen / 20;
            RegenerateEnergyEvent regenerateEnergyEvent = new RegenerateEnergyEvent(player, regen, EnergyEvent.Cause.NATURAL);
            if (!regenerateEnergyEvent.callEvent()) continue;
            energy.addEnergy(regenerateEnergyEvent.getEnergy());
        }
    }

    /**
     * Updates the max amount of energy for a player
     * @param player the player to update the max energy for
     */
    public void updateMax(Player player) {
        UtilServer.runTaskAsync(plugin, () -> {
            final double configuredMax = energyConfig.get().getMaxEnergy();
            final UpdateMaxEnergyEvent event = new UpdateMaxEnergyEvent(player, configuredMax);
            double max = event.callEvent() ? event.getNewMax() : configuredMax;
            getEnergyObject(player.getUniqueId()).setMax(max);
        });

    }

    /**
     * Adds the ID to the map if it is not already
     * @param id
     */
    private void addToMap(UUID id) {
        energyMap.computeIfAbsent(id, (key) -> {
            final Player player = Bukkit.getPlayer(key);
            final double configuredMax = energyConfig.get().getMaxEnergy();
            if (player == null) return new Energy(configuredMax, configuredMax, 0);
            final UpdateMaxEnergyEvent event = new UpdateMaxEnergyEvent(player, configuredMax);
            double max = event.callEvent() ? event.getNewMax() : configuredMax;
            return new Energy(max, max, 0);
        });
    }

    public double getMaxEnergy() {
        return energyConfig.get().getMaxEnergy();
    }

    public double getEnergyPerSecond() {
        return energyConfig.get().getEnergyPerSecond();
    }

    public double getNerfedEnergyPerSecond() {
        return energyConfig.get().getNerfedEnergyPerSecond();
    }

}
