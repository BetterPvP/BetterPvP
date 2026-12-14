package me.mykindos.betterpvp.shops.npc;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.scene.behavior.ModelEngineScriptDispatcher;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.npc.NPC;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionManager;
import me.mykindos.betterpvp.shops.npc.impl.AuctionHouseNPC;
import me.mykindos.betterpvp.shops.npc.impl.Shopkeeper1NPC;
import me.mykindos.betterpvp.shops.npc.impl.Shopkeeper2NPC;
import me.mykindos.betterpvp.shops.npc.impl.Shopkeeper3NPC;
import me.mykindos.betterpvp.shops.npc.impl.ShopkeeperFishermanNPC;
import me.mykindos.betterpvp.shops.npc.impl.ShopkeeperSitNPC;
import me.mykindos.betterpvp.shops.npc.impl.attuner.AttunerNPC;
import me.mykindos.betterpvp.shops.npc.impl.reforger.ReforgerNPC;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@Singleton
public class ShopkeeperNPCFactory extends SceneObjectFactory {

    private final ShopManager shopManager;
    private final AuctionManager auctionManager;
    private final ItemFactory itemFactory;
    private final RuneSlotDistributionRegistry runeDistributionRegistry;
    private final PurityReforgeBiasRegistry biasRegistry;

    private final Provider<ModelEngineScriptDispatcher> dispatcher;
    private final Shops plugin;

    @Inject
    ShopkeeperNPCFactory(SceneObjectRegistry registry, ShopManager shopManager, AuctionManager auctionManager,
                         ItemFactory itemFactory, RuneSlotDistributionRegistry runeDistributionRegistry,
                         PurityReforgeBiasRegistry biasRegistry, Provider<ModelEngineScriptDispatcher> dispatcher,
                         Shops plugin) {
        this.dispatcher = dispatcher;
        super("shops", registry);
        this.shopManager = shopManager;
        this.auctionManager = auctionManager;
        this.itemFactory = itemFactory;
        this.runeDistributionRegistry = runeDistributionRegistry;
        this.biasRegistry = biasRegistry;
        this.plugin = plugin;
    }

    @Override
    public String[] getTypes() {
        return new String[]{
                "fisherman",
                "resource_merchant",
                "blacksmith",
                "block_merchant",
                "farmer",
                "lumberjack",
                "auctioneer",
                "attuner",
                "reforger"
        };
    }

    @Override
    public NPC spawnDefault(@NotNull Location location, @NotNull String type) {
        return switch (type) {
            case "fisherman" ->
                    spawn(new ShopkeeperFishermanNPC(this, shopManager, "Fisherman", "Gillbert", "skin_fisherman"), backingEntity(location));
            case "resource_merchant" -> {
                List<ItemStack> items = List.of(
                        ItemStack.of(Material.DIAMOND),
                        ItemStack.of(Material.GOLD_INGOT),
                        ItemStack.of(Material.IRON_INGOT),
                        ItemStack.of(Material.NETHERITE_INGOT),
                        ItemStack.of(Material.EMERALD)
                );
                yield spawn(new Shopkeeper1NPC(this, shopManager, "Resource Merchant", "Orelando", "skin_resource_merchant", items), backingEntity(location));
            }
            case "blacksmith" ->
                    spawn(new Shopkeeper2NPC(this, shopManager, "Blacksmith", "Garrick", "skin_blacksmith"), backingEntity(location));
            case "block_merchant" ->
                    spawn(new Shopkeeper2NPC(this, shopManager, "Block Merchant", "Brock", "skin_block_merchant"), backingEntity(location));
            case "farmer" ->
                    spawn(new Shopkeeper3NPC(this, shopManager, "Farmer", "Wesley", "skin_farmer"), backingEntity(location));
            case "lumberjack" ->
                    spawn(new ShopkeeperSitNPC(this, shopManager, "Lumberjack", "Tim Burr", "skin_lumberjack"), backingEntity(location));
            case "auctioneer" ->
                    spawn(new AuctionHouseNPC(this, auctionManager, "Auctioneer", "Baxter", "skin_auctioneer"), backingEntity(location));
            case "attuner" -> spawn(new AttunerNPC(plugin, this, dispatcher, runeDistributionRegistry, itemFactory, "Attuner", "Josh", "skin_attuner"), backingEntity(location));
            case "reforger" ->
                    spawn(new ReforgerNPC(plugin, this, dispatcher, biasRegistry, itemFactory, "Reforger", "Ragnar", "skin_reforger"), backingEntity(location));
            default -> throw new IllegalArgumentException("Invalid shopkeeper type: " + type);
        };
    }
}
