package me.mykindos.betterpvp.core.item.impl.cannon;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.TooltipSpriteComponent;
import me.mykindos.betterpvp.core.item.config.Config;
import me.mykindos.betterpvp.core.item.impl.cannon.ability.CannonPlaceAbility;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;

@Singleton
@ItemKey("core:cannon")
@PluginAdapter("ModelEngine")
@EqualsAndHashCode(callSuper = false)
public class CannonItem extends BaseItem implements Reloadable {

    private final CannonPlaceAbility cannonPlaceAbility;

    @Inject
    CannonItem(Core core, CannonPlaceAbility cannonPlaceAbility) {
        super(translatableName("core.item.cannon.name"), Item.model("cannon", 64), ItemGroup.WEAPON, ItemRarity.UNCOMMON);
        this.cannonPlaceAbility = cannonPlaceAbility;
        this.cannonPlaceAbility.setConsumesItem(true);
        addBaseComponent(InteractionContainerComponent.builder()
                .root(InteractionInputs.RIGHT_CLICK, cannonPlaceAbility)
                .build());
        addBaseComponent(TooltipSpriteComponent.of("\uE003"));
    }

    @Override
    public void reload() {
        final Config config = Config.item(Core.class, this);
        double cooldown = config.getConfig("cooldown", 30.0, Double.class);
        cannonPlaceAbility.setCooldown(cooldown);
    }
}
