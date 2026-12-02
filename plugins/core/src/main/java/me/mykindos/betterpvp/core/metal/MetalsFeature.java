package me.mykindos.betterpvp.core.metal;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.metal.casting.CastingMoldBootstrap;
import me.mykindos.betterpvp.core.metal.casting.IngotCastingMold;

/**
 * Steel, runesteel and fissure quartz: their ingots, ores and blocks, the ingot casting mold, and the smelting,
 * casting and crafting recipes that make them.
 */
public final class MetalsFeature implements Feature {

    private final FeatureContent content;
    private final MetalRecipeBootstrap metalRecipes;
    private final CastingMoldBootstrap castingRecipes;

    @Inject
    MetalsFeature(Steel.Ingot steelIngot, Steel.Block steelBlock, Steel.BlockItem steelBlockItem,
                  Runesteel.OreBlock runebloodOre, Runesteel.OreBlockItem runebloodOreItem,
                  Runesteel.Fragment runebloodFragment, Runesteel.Ingot runesteelIngot,
                  Runesteel.Billet runesteelBillet, Runesteel.Block runesteelBlock,
                  Runesteel.BlockItem runesteelBlockItem, FissureQuartz.Item fissureQuartz,
                  FissureQuartz.Ore fissureQuartzOre, FissureQuartz.OreItem fissureQuartzOreItem,
                  FissureQuartz.DeepslateOre fissureQuartzDeepslateOre,
                  FissureQuartz.DeepslateOreItem fissureQuartzDeepslateOreItem, IngotCastingMold ingotCastingMold,
                  MetalRecipeBootstrap metalRecipes, CastingMoldBootstrap castingRecipes) {
        this.content = FeatureContent.builder()
                .items(steelIngot, steelBlockItem, runebloodOreItem, runebloodFragment, runesteelIngot,
                        runesteelBillet, runesteelBlockItem, fissureQuartz, fissureQuartzOreItem,
                        fissureQuartzDeepslateOreItem, ingotCastingMold)
                .smartBlocks(steelBlock, runebloodOre, runesteelBlock, fissureQuartzOre, fissureQuartzDeepslateOre)
                .build();
        this.metalRecipes = metalRecipes;
        this.castingRecipes = castingRecipes;
    }

    @Override
    public FeatureContent content() {
        return content;
    }

    /** The recipes run after every feature's items are registered, so the items they use already exist. */
    @Override
    public void enable() {
        metalRecipes.register();
        castingRecipes.register();
    }
}
