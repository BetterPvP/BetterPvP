package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.item.ability.EnergyBoost;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.FallbackItem;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.config.Config;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.inventory.ItemStack;

@Singleton
@ItemKey("champions:energy_apple")
@FallbackItem(Material.APPLE)
@EqualsAndHashCode(callSuper = false)
public class EnergyApple extends BaseItem implements Reloadable {

    private final EnergyBoost energyBoost;

    @Inject
    EnergyApple(EnergyService energyService, CooldownManager cooldownManager) {
        super(translatableName("champions.item.energy-apple.name"), ItemStack.of(Material.APPLE), ItemGroup.CONSUMABLE, ItemRarity.UNCOMMON);
        final SoundEffect soundEffect = new SoundEffect(Sound.ENTITY_PLAYER_BURP, 1f, 1f);
        this.energyBoost = new EnergyBoost(energyService, cooldownManager, soundEffect);
        energyBoost.setConsumesItem(true);
        addBaseComponent(InteractionContainerComponent.builder()
                .root(InteractionInputs.RIGHT_CLICK, energyBoost)
                .build());
    }

    @Override
    public void reload() {
        final Config config = Config.item(Champions.class, this);
        double energy = config.getConfig("energy", 25.0, Double.class);
        double cooldown = config.getConfig("cooldown", 10.0, Double.class);
        energyBoost.setEnergy(energy);
        energyBoost.setCooldown(cooldown);
    }
}
