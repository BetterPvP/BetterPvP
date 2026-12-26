package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import me.mykindos.betterpvp.core.content.ContentFeature;
import me.mykindos.betterpvp.core.cutscene.CutscenesFeature;
import me.mykindos.betterpvp.core.light.LightFeature;
import me.mykindos.betterpvp.core.loot.LootFeature;
import me.mykindos.betterpvp.core.loot.chest.LootChestsFeature;
import me.mykindos.betterpvp.core.quest.QuestsFeature;
import me.mykindos.betterpvp.core.quest.npc.QuestNpcsFeature;
import me.mykindos.betterpvp.core.scene.SceneFeature;
import me.mykindos.betterpvp.core.scene.behavior.SceneScriptsFeature;
import me.mykindos.betterpvp.core.scene.mob.SceneMobsFeature;
import me.mykindos.betterpvp.core.sound.SoundFeature;
import me.mykindos.betterpvp.core.supplycrate.SupplyCratesFeature;
import me.mykindos.betterpvp.core.models.PlacedModelsFeature;
import me.mykindos.betterpvp.core.world.WorldFeature;
import me.mykindos.betterpvp.core.world.construction.ConstructionFeature;
import me.mykindos.betterpvp.core.world.content.ModelContentFeature;
import me.mykindos.betterpvp.core.world.content.WorldContentFeature;
import me.mykindos.betterpvp.core.world.excursion.ExcursionsFeature;
import me.mykindos.betterpvp.core.world.logger.WorldLoggerFeature;
import me.mykindos.betterpvp.core.world.schematic.SchematicFeature;
import me.mykindos.betterpvp.core.world.settler.SettlersFeature;
import me.mykindos.betterpvp.core.world.site.SitesFeature;
import me.mykindos.betterpvp.core.world.zone.ZonesFeature;

/**
 * The features of core's worlds, scenes, quests and their content: the packages {@code world}, {@code scene},
 * {@code quest}, {@code cutscene}, {@code loot}, {@code supplycrate}, {@code content}, {@code light} and {@code sound},
 * one {@code @Binds @IntoMap @ClassKey} block per feature in class-name order.
 */
@Module
interface CoreWorldFeatures {
    @Binds
    @IntoMap
    @ClassKey(ConstructionFeature.class)
    Feature construction(ConstructionFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ContentFeature.class)
    Feature content(ContentFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CutscenesFeature.class)
    Feature cutscenes(CutscenesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ExcursionsFeature.class)
    Feature excursions(ExcursionsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(LightFeature.class)
    Feature light(LightFeature feature);

    @Binds
    @IntoMap
    @ClassKey(LootChestsFeature.class)
    Feature lootChests(LootChestsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(LootFeature.class)
    Feature loot(LootFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ModelContentFeature.class)
    Feature modelContent(ModelContentFeature feature);

    @Binds
    @IntoMap
    @ClassKey(QuestNpcsFeature.class)
    Feature questNpcs(QuestNpcsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(QuestsFeature.class)
    Feature quests(QuestsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SceneFeature.class)
    Feature scene(SceneFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SceneMobsFeature.class)
    Feature sceneMobs(SceneMobsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SceneScriptsFeature.class)
    Feature sceneScripts(SceneScriptsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SchematicFeature.class)
    Feature schematic(SchematicFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SettlersFeature.class)
    Feature settlers(SettlersFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SitesFeature.class)
    Feature sites(SitesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SoundFeature.class)
    Feature sound(SoundFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SupplyCratesFeature.class)
    Feature supplyCrates(SupplyCratesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(PlacedModelsFeature.class)
    Feature placedModels(PlacedModelsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WorldContentFeature.class)
    Feature worldContent(WorldContentFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WorldFeature.class)
    Feature world(WorldFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WorldLoggerFeature.class)
    Feature worldLogger(WorldLoggerFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ZonesFeature.class)
    Feature zones(ZonesFeature feature);

}
