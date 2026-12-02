package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import me.mykindos.betterpvp.core.block.SmartBlocksFeature;
import me.mykindos.betterpvp.core.block.impl.CoreBlocksFeature;
import me.mykindos.betterpvp.core.client.ClientsFeature;
import me.mykindos.betterpvp.core.client.achievements.impl.AchievementsFeature;
import me.mykindos.betterpvp.core.client.achievements.impl.AchievementsModule;
import me.mykindos.betterpvp.core.client.gamer.GamersFeature;
import me.mykindos.betterpvp.core.client.punishments.PunishmentsFeature;
import me.mykindos.betterpvp.core.client.stats.ClientStatsFeature;
import me.mykindos.betterpvp.core.interaction.InteractionsFeature;
import me.mykindos.betterpvp.core.item.adapter.MythicItemsFeature;
import me.mykindos.betterpvp.core.item.command.ItemCommandsFeature;
import me.mykindos.betterpvp.core.item.component.impl.ComponentItemsFeature;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketablesFeature;
import me.mykindos.betterpvp.core.item.component.impl.uuid.ItemUuidsFeature;
import me.mykindos.betterpvp.core.item.impl.ItemsFeature;
import me.mykindos.betterpvp.core.item.impl.buildersbox.BuildersBoxFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonballsFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonsFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.loader.CannonWorldFeature;
import me.mykindos.betterpvp.core.item.listener.ItemListenersFeature;
import me.mykindos.betterpvp.core.item.reforging.powder.ReforgingPowdersFeature;
import me.mykindos.betterpvp.core.item.remapper.ItemPacketsFeature;
import me.mykindos.betterpvp.core.metal.MetalsFeature;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingFeature;
import me.mykindos.betterpvp.core.repair.SalvageFeature;

/**
 * The features of core's items, blocks, recipes, metals, repair, interactions and clients: the packages {@code item},
 * {@code block}, {@code recipe}, {@code anvil}, {@code imbuement}, {@code metal}, {@code repair}, {@code interaction}
 * and {@code client}. Each lane of the move to Dagger adds its features to its own file, one
 * {@code @Binds @IntoMap @ClassKey} block per feature in class-name order, so lanes don't conflict.
 */
@Module(includes = AchievementsModule.class)
interface CoreItemFeatures {

    @Binds
    @IntoMap
    @ClassKey(AchievementsFeature.class)
    Feature achievements(AchievementsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(BuildersBoxFeature.class)
    Feature buildersBox(BuildersBoxFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CannonballsFeature.class)
    Feature cannonballs(CannonballsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CannonsFeature.class)
    Feature cannons(CannonsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CannonWorldFeature.class)
    Feature cannonWorld(CannonWorldFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClientsFeature.class)
    Feature clients(ClientsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClientStatsFeature.class)
    Feature clientStats(ClientStatsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ComponentItemsFeature.class)
    Feature componentItems(ComponentItemsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CoreBlocksFeature.class)
    Feature coreBlocks(CoreBlocksFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CraftingFeature.class)
    Feature crafting(CraftingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(GamersFeature.class)
    Feature gamers(GamersFeature feature);

    @Binds
    @IntoMap
    @ClassKey(InteractionsFeature.class)
    Feature interactions(InteractionsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemCommandsFeature.class)
    Feature itemCommands(ItemCommandsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemListenersFeature.class)
    Feature itemListeners(ItemListenersFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemPacketsFeature.class)
    Feature itemPackets(ItemPacketsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemsFeature.class)
    Feature items(ItemsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemUuidsFeature.class)
    Feature itemUuids(ItemUuidsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MetalsFeature.class)
    Feature metals(MetalsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MythicItemsFeature.class)
    Feature mythicItems(MythicItemsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(PunishmentsFeature.class)
    Feature punishments(PunishmentsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ReforgingPowdersFeature.class)
    Feature reforgingPowders(ReforgingPowdersFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SalvageFeature.class)
    Feature salvage(SalvageFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SmartBlocksFeature.class)
    Feature smartBlocks(SmartBlocksFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SocketablesFeature.class)
    Feature socketables(SocketablesFeature feature);

}
