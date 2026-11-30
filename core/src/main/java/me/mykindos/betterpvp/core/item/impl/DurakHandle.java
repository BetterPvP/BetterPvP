package me.mykindos.betterpvp.core.item.impl;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.anvil.AnvilRecipe;
import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import org.bukkit.NamespacedKey;

import java.util.Map;

@Singleton
@ItemKey("core:durak_handle")
public class DurakHandle extends BaseItem {

    private transient boolean registered;

    @Inject
    DurakHandle() {
        super(translatableName("core.item.durak-handle.name"), Item.model("durak_handle"), ItemGroup.MATERIAL, ItemRarity.LEGENDARY);
    }

    @Inject
    void registerRecipe(AnvilRecipeRegistry registry, ItemRegistry itemRegistry, ItemFactory itemFactory,
                        Duskhide duskhide, Blackroot blackroot, MagicSeal magicSeal) {
        if (registered) return;
        registered = true;
        final Map<BaseItem, Integer> ingredients = Map.of(
                duskhide, 3,
                blackroot, 10,
                magicSeal, 1
        );

        final AnvilRecipe recipe = new AnvilRecipe(
                ingredients,
                this,
                5,
                itemFactory
        );
        registry.registerRecipe(new NamespacedKey("core", "durak_handle"), recipe);
    }
}

