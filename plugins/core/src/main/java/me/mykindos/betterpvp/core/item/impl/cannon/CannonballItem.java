package me.mykindos.betterpvp.core.item.impl.cannon;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.impl.cannon.ability.CannonballReloadAbility;

@Singleton
@ItemKey("core:cannonball")
@EqualsAndHashCode(callSuper = false)
public class CannonballItem extends BaseItem {

    @Inject
    CannonballItem(Core core, CannonballReloadAbility cannonballReloadAbility) {
        super(translatableName("core.item.cannonball.name"), Item.model("cannonball", 16), ItemGroup.MATERIAL, ItemRarity.UNCOMMON);
        cannonballReloadAbility.setConsumesItem(true);
        addBaseComponent(InteractionContainerComponent.builder()
                .root(InteractionInputs.RIGHT_CLICK, cannonballReloadAbility)
                .build());
    }

} 