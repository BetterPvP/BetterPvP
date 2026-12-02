package me.mykindos.betterpvp.champions.item;

import io.papermc.paper.datacomponent.DataComponentTypes;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.item.ability.EffectRouletteAbility;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.config.Config;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

@Singleton
@ItemKey("champions:suspicious_stew")
@EqualsAndHashCode(callSuper = false)
public class SuspiciousStew extends BaseItem implements Reloadable {

    private static final ItemStack model;
    private final EffectRouletteAbility effectRouletteAbility;

    static {
        model = ItemStack.of(Material.SUSPICIOUS_STEW);
        model.setData(DataComponentTypes.MAX_STACK_SIZE, 64);
        model.unsetData(DataComponentTypes.CONSUMABLE);
    }

    @Inject
    SuspiciousStew(EffectRouletteAbility effectRouletteAbility) {
        super(translatableName("champions.item.suspicious-stew.name"), model, ItemGroup.CONSUMABLE, ItemRarity.UNCOMMON);
        this.effectRouletteAbility = effectRouletteAbility;
        this.effectRouletteAbility.setConsumesItem(true);
        addBaseComponent(InteractionContainerComponent.builder()
                .root(InteractionInputs.RIGHT_CLICK, effectRouletteAbility)
                .build());
    }

    @Override
    public void reload() {
        final Config config = Config.item(Champions.class, this);
        double duration = config.getConfig("duration", 5.0, Double.class);
        double cooldown = config.getConfig("cooldown", 8.0, Double.class);
        effectRouletteAbility.setDuration(duration);
        effectRouletteAbility.setCooldown(cooldown);
    }
}
