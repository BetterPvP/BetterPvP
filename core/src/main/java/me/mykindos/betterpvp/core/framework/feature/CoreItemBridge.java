package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.AbstractModule;
import com.google.inject.TypeLiteral;
import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.block.SmartBlockRegistry;
import me.mykindos.betterpvp.core.block.data.manager.SmartBlockDataManager;
import me.mykindos.betterpvp.core.block.impl.anvil.operation.AnvilOperationResolver;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategoryManager;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.network.PlayerChanges;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.punishments.PunishmentHandler;
import me.mykindos.betterpvp.core.client.punishments.PunishmentRepository;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatBuilder;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeBootstrap;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemLoader;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.access.RestrictedAccess;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypeRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDController;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDManager;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.item.impl.Blackroot;
import me.mykindos.betterpvp.core.item.impl.CharcoalItem;
import me.mykindos.betterpvp.core.item.impl.Cloth;
import me.mykindos.betterpvp.core.item.impl.CutStone;
import me.mykindos.betterpvp.core.item.impl.EternalFlame;
import me.mykindos.betterpvp.core.item.impl.RunicDust;
import me.mykindos.betterpvp.core.item.impl.RunicPlate;
import me.mykindos.betterpvp.core.item.impl.ShadowQuill;
import me.mykindos.betterpvp.core.item.impl.ability.EndlessQuiverAbility;
import me.mykindos.betterpvp.core.item.impl.buildersbox.BuildersBox;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonItem;
import me.mykindos.betterpvp.core.item.impl.cannon.ammo.CannonAmmoRegistry;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonConfig;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonFactory;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonStore;
import me.mykindos.betterpvp.core.item.impl.cannon.ride.CannonRideService;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerConfig;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerInteraction;
import me.mykindos.betterpvp.core.item.menu.viewer.RecipeBrowsing;
import me.mykindos.betterpvp.core.item.model.override.ItemModelOverrideService;
import me.mykindos.betterpvp.core.item.overload.OverloadConfig;
import me.mykindos.betterpvp.core.item.pagination.LoreRotationClock;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.item.purity.distribution.PurityDistributionRegistry;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import me.mykindos.betterpvp.core.item.temper.TemperService;
import me.mykindos.betterpvp.core.metal.Runesteel.OreBlock;
import me.mykindos.betterpvp.core.metal.casting.CastingMoldRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingManager;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.menu.CraftingTableMenus;
import me.mykindos.betterpvp.core.recipe.minecraft.MinecraftCraftingRecipeAdapter;
import me.mykindos.betterpvp.core.recipe.smelting.AlloyRegistry;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.smelting.SmeltingService;
import me.mykindos.betterpvp.core.repair.RepairConfig;
import me.mykindos.betterpvp.core.repair.RepairService;
import me.mykindos.betterpvp.core.repair.SalvageConfig;
import me.mykindos.betterpvp.core.repair.SalvageService;

/**
 * Hands Guice the instances {@link CoreComponent} builds for core's items, blocks, recipes, metals, repair,
 * interactions and clients ({@code item}, {@code block}, {@code recipe}, {@code anvil}, {@code imbuement},
 * {@code metal}, {@code repair}, {@code interaction} and {@code client}), so a class Guice still builds gets the same
 * one. Each lane adds its bindings here in type-name order, with its typed configs last.
 */
final class CoreItemBridge extends AbstractModule {

    private final CoreComponent component;

    CoreItemBridge(CoreComponent component) {
        this.component = component;
    }

    @Override
    protected void configure() {
        bind(AchievementCategoryManager.class).toProvider(component::achievementCategoryManager);
        bind(AchievementManager.class).toProvider(component::achievementManager);
        bind(AlloyRegistry.class).toProvider(component::alloyRegistry);
        bind(AnvilOperationResolver.class).toProvider(component::anvilOperationResolver);
        bind(AnvilRecipeRegistry.class).toProvider(component::anvilRecipeRegistry);
        bind(Blackroot.class).toProvider(component::blackroot);
        bind(BuildersBox.class).toProvider(component::buildersBox);
        bind(CannonAmmoRegistry.class).toProvider(component::cannonAmmoRegistry);
        bind(CannonConfig.class).toProvider(component::cannonConfig);
        bind(CannonFactory.class).toProvider(component::cannonFactory);
        bind(CannonItem.class).toProvider(component::cannonItem);
        bind(CannonRideService.class).toProvider(component::cannonRideService);
        bind(CannonService.class).toProvider(component::cannonService);
        bind(CannonStore.class).toProvider(component::cannonStore);
        bind(CastingMoldRecipeRegistry.class).toProvider(component::castingMoldRecipeRegistry);
        bind(CharcoalItem.class).toProvider(component::charcoalItem);
        bind(ClientManager.class).toProvider(component::clientManager);
        bind(ClientSQLLayer.class).toProvider(component::clientSQLLayer);
        bind(Cloth.class).toProvider(component::cloth);
        bind(ComponentLookupService.class).toProvider(component::componentLookupService);
        bind(ComponentSerializationRegistry.class).toProvider(component::componentSerializationRegistry);
        bind(CraftingManager.class).toProvider(component::craftingManager);
        bind(CraftingRecipeRegistry.class).toProvider(component::craftingRecipeRegistry);
        bind(CraftingTableMenus.class).toProvider(component::craftingTableMenus);
        bind(CutStone.class).toProvider(component::cutStone);
        bind(EndlessQuiverAbility.class).toProvider(component::endlessQuiverAbility);
        bind(EternalFlame.class).toProvider(component::eternalFlame);
        bind(ImbuementRecipeBootstrap.class).toProvider(component::imbuementRecipeBootstrap);
        bind(ImbuementRecipeRegistry.class).toProvider(component::imbuementRecipeRegistry);
        bind(ItemFactory.class).toProvider(component::itemFactory);
        bind(ItemLoader.class).toProvider(component::itemLoader);
        bind(ItemModelOverrideService.class).toProvider(component::itemModelOverrideService);
        bind(ItemRegistry.class).toProvider(component::itemRegistry);
        bind(LoreRotationClock.class).toProvider(component::loreRotationClock);
        bind(MinecraftCraftingRecipeAdapter.class).toProvider(component::minecraftCraftingRecipeAdapter);
        bind(OfflineMessagesHandler.class).toProvider(component::offlineMessagesHandler);
        bind(OreBlock.class).toProvider(component::runesteelOreBlock);
        bind(PlayerChanges.class).toProvider(component::playerChanges);
        bind(PunishmentHandler.class).toProvider(component::punishmentHandler);
        bind(PunishmentRepository.class).toProvider(component::punishmentRepository);
        bind(PurityDistributionRegistry.class).toProvider(component::purityDistributionRegistry);
        bind(PurityReforgeBiasRegistry.class).toProvider(component::purityReforgeBiasRegistry);
        bind(RealmManager.class).toProvider(component::realmManager);
        bind(RecipeBrowsing.class).toProvider(component::recipeBrowsing);
        bind(RecipeRegistries.class).toProvider(component::recipeRegistries);
        bind(RepairService.class).toProvider(component::repairService);
        bind(RestrictedAccess.class).toProvider(component::restrictedAccess);
        bind(RuleManager.class).toProvider(component::ruleManager);
        bind(RuneSlotDistributionRegistry.class).toProvider(component::runeSlotDistributionRegistry);
        bind(RunicDust.class).toProvider(component::runicDust);
        bind(RunicPlate.class).toProvider(component::runicPlate);
        bind(SalvageService.class).toProvider(component::salvageService);
        bind(ShadowQuill.class).toProvider(component::shadowQuill);
        bind(SmartBlockDataManager.class).toProvider(component::smartBlockDataManager);
        bind(SmartBlockFactory.class).toProvider(component::smartBlockFactory);
        bind(SmartBlockRegistry.class).toProvider(component::smartBlockRegistry);
        bind(SmeltingRecipeRegistry.class).toProvider(component::smeltingRecipeRegistry);
        bind(SmeltingService.class).toProvider(component::smeltingService);
        bind(SocketableRegistry.class).toProvider(component::socketableRegistry);
        bind(StatBuilder.class).toProvider(component::statBuilder);
        bind(StatTypeRegistry.class).toProvider(component::statTypeRegistry);
        bind(TemperService.class).toProvider(component::temperService);
        bind(TreeFellerInteraction.class).toProvider(component::treeFellerInteraction);
        bind(UUIDController.class).toProvider(component::uuidController);
        bind(UUIDManager.class).toProvider(component::uuidManager);
        bind(new TypeLiteral<TypedConfig<ClientConfig>>() {}).toProvider(component::clientConfig);
        bind(new TypeLiteral<TypedConfig<OverloadConfig>>() {}).toProvider(component::overloadConfig);
        bind(new TypeLiteral<TypedConfig<RepairConfig>>() {}).toProvider(component::repairConfig);
        bind(new TypeLiteral<TypedConfig<SalvageConfig>>() {}).toProvider(component::salvageConfig);
        bind(new TypeLiteral<TypedConfig<TreeFellerConfig>>() {}).toProvider(component::treeFellerConfig);
    }

}
