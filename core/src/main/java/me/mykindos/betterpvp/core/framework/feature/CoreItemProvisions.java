package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.anvil.AnvilRecipeRegistry;
import me.mykindos.betterpvp.core.block.data.manager.SmartBlockDataManager;
import me.mykindos.betterpvp.core.block.impl.anvil.operation.AnvilOperationResolver;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.network.PlayerChanges;
import me.mykindos.betterpvp.core.client.punishments.PunishmentHandler;
import me.mykindos.betterpvp.core.client.punishments.PunishmentRepository;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer;
import me.mykindos.betterpvp.core.client.stats.StatBuilder;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeBootstrap;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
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
import me.mykindos.betterpvp.core.item.impl.buildersbox.BuildersBox;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonItem;
import me.mykindos.betterpvp.core.item.impl.cannon.ammo.CannonAmmoRegistry;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonConfig;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonFactory;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonStore;
import me.mykindos.betterpvp.core.item.impl.cannon.ride.CannonRideService;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerConfig;
import me.mykindos.betterpvp.core.item.overload.OverloadConfig;
import me.mykindos.betterpvp.core.item.pagination.LoreRotationClock;
import me.mykindos.betterpvp.core.item.purity.distribution.PurityDistributionRegistry;
import me.mykindos.betterpvp.core.metal.Runesteel.OreBlock;
import me.mykindos.betterpvp.core.metal.casting.CastingMoldRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingManager;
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
 * What {@link CoreComponent} hands out for core's items, blocks, recipes, metals, repair, interactions and clients
 * ({@code item}, {@code block}, {@code recipe}, {@code anvil}, {@code imbuement}, {@code metal}, {@code repair},
 * {@code interaction} and {@code client}) beyond {@link CoreServices}. Only classes Guice still builds ask for these,
 * through the bridge. Each lane adds its provisions here in type-name order, with its typed configs last.
 */
public interface CoreItemProvisions {

    AlloyRegistry alloyRegistry();

    AnvilOperationResolver anvilOperationResolver();

    AnvilRecipeRegistry anvilRecipeRegistry();

    Blackroot blackroot();

    BuildersBox buildersBox();

    CannonAmmoRegistry cannonAmmoRegistry();

    CannonConfig cannonConfig();

    CannonFactory cannonFactory();

    CannonItem cannonItem();

    CannonRideService cannonRideService();

    CannonStore cannonStore();

    CastingMoldRecipeRegistry castingMoldRecipeRegistry();

    CharcoalItem charcoalItem();

    ClientSQLLayer clientSQLLayer();

    Cloth cloth();

    ComponentSerializationRegistry componentSerializationRegistry();

    CraftingManager craftingManager();

    CraftingTableMenus craftingTableMenus();

    CutStone cutStone();

    EternalFlame eternalFlame();

    ImbuementRecipeBootstrap imbuementRecipeBootstrap();

    ImbuementRecipeRegistry imbuementRecipeRegistry();

    LoreRotationClock loreRotationClock();

    MinecraftCraftingRecipeAdapter minecraftCraftingRecipeAdapter();

    OreBlock runesteelOreBlock();

    PlayerChanges playerChanges();

    PunishmentHandler punishmentHandler();

    PunishmentRepository punishmentRepository();

    PurityDistributionRegistry purityDistributionRegistry();

    RepairService repairService();

    RuleManager ruleManager();

    RunicDust runicDust();

    RunicPlate runicPlate();

    SalvageService salvageService();

    ShadowQuill shadowQuill();

    SmartBlockDataManager smartBlockDataManager();

    SmeltingRecipeRegistry smeltingRecipeRegistry();

    SmeltingService smeltingService();

    SocketableRegistry socketableRegistry();

    StatBuilder statBuilder();

    StatTypeRegistry statTypeRegistry();

    UUIDController uuidController();

    UUIDManager uuidManager();

    TypedConfig<ClientConfig> clientConfig();

    TypedConfig<OverloadConfig> overloadConfig();

    TypedConfig<RepairConfig> repairConfig();

    TypedConfig<SalvageConfig> salvageConfig();

    TypedConfig<TreeFellerConfig> treeFellerConfig();

}
