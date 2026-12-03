package me.mykindos.betterpvp.core.metal.casting;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.ItemKey;

@Singleton
@ItemKey("core:ingot_casting_mold")
public class IngotCastingMold extends CastingMold {

    @Inject
    IngotCastingMold() {
        super(translatableName("core.item.ingot-casting-mold.name"), "ingot");
    }
}
