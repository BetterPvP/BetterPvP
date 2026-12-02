package me.mykindos.betterpvp.core.metal.casting;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.metal.Runesteel;
import me.mykindos.betterpvp.core.metal.Steel;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

@Singleton
public class CastingMoldBootstrap {

    private final ItemFactory itemFactory;
    private final CastingMoldRecipeRegistry recipeRegistry;
    private final Steel.Ingot steelIngot;
    private final Steel.Alloy steelAlloy;
    private final Runesteel.Ingot runesteelIngot;
    private final Runesteel.Alloy runesteelAlloy;
    private final IngotCastingMold ingotBase;

    @Inject
    CastingMoldBootstrap(ItemFactory itemFactory, CastingMoldRecipeRegistry recipeRegistry, Steel.Ingot steelIngot,
                         Steel.Alloy steelAlloy, Runesteel.Ingot runesteelIngot, Runesteel.Alloy runesteelAlloy,
                         IngotCastingMold ingotBase) {
        this.itemFactory = itemFactory;
        this.recipeRegistry = recipeRegistry;
        this.steelIngot = steelIngot;
        this.steelAlloy = steelAlloy;
        this.runesteelIngot = runesteelIngot;
        this.runesteelAlloy = runesteelAlloy;
        this.ingotBase = ingotBase;
    }

    private NamespacedKey key(String name) {
        return new NamespacedKey(JavaPlugin.getPlugin(Core.class), name);
    }

    public void register() {
        recipeRegistry.registerRecipe(key("steel"), new CastingMoldRecipe(ingotBase, 1000, steelAlloy, steelIngot, itemFactory));
        recipeRegistry.registerRecipe(key("runesteel"), new CastingMoldRecipe(ingotBase, 1000, runesteelAlloy, runesteelIngot, itemFactory));
    }

}
