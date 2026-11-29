package me.mykindos.betterpvp.champions.item;

import com.destroystokyo.paper.ParticleBuilder;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.UseEffects;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.item.ability.RegenerationShieldAbility;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.TooltipSpriteComponent;
import me.mykindos.betterpvp.core.item.component.impl.temper.TemperComponent;
import me.mykindos.betterpvp.core.item.config.Config;
import me.mykindos.betterpvp.core.item.impl.ColossusFragment;
import me.mykindos.betterpvp.core.item.impl.DurakHandle;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import me.mykindos.betterpvp.core.item.temper.TemperProfile;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.metal.Runesteel;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.ShapedCraftingRecipe;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;

@Singleton
@BPvPListener
@EqualsAndHashCode(callSuper = true)
@ItemKey("champions:giants_broadsword")
public class GiantsBroadsword extends WeaponItem implements Listener, Reloadable {

    private static final ItemStack model;

    static {
        model = Item.model("giants_broadsword");
        model.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                .consumeSeconds(Float.MAX_VALUE)
                .animation(ItemUseAnimation.NONE)
//                .animation(ItemUseAnimation.SPEAR)
                .build());
        model.setData(DataComponentTypes.USE_EFFECTS, UseEffects.useEffects()
                .canSprint(true)
                .speedMultiplier(1f)
                .build());
    }

    private transient boolean registered;
    private final RegenerationShieldAbility regenerationShieldAbility;

    @EqualsAndHashCode.Exclude
    private final Set<UUID> holdingPlayers = new HashSet<>();
    @EqualsAndHashCode.Exclude
    private final ItemFactory itemFactory;

    @Inject
    GiantsBroadsword(Champions champions,
                            RegenerationShieldAbility regenerationShieldAbility,
                            ItemFactory itemFactory) {
        super(champions, translatableName("champions.item.giants-broadsword.name"), model, ItemRarity.LEGENDARY);
        this.itemFactory = itemFactory;
        this.regenerationShieldAbility = regenerationShieldAbility;

        // Add abilities to container
        addBaseComponent(InteractionContainerComponent.builder()
                .root(InteractionInputs.HOLD_RIGHT_CLICK, regenerationShieldAbility)
                .build());
        addBaseComponent(TooltipSpriteComponent.of("\uE005"));
        addSerializableComponent(new TemperComponent(TemperProfile.mediumFast()));
    }

    @Override
    public void reload() {
        super.reload();
        final Config config = Config.item(Champions.class, this);
        
        // Configure RegenerationShield ability
        regenerationShieldAbility.setRegenerationAmplifier(config.getConfig("regenAmplifier", 5, Integer.class));
        getComponent(TemperComponent.class).ifPresent(temper -> temper.getProfile().configure(config));
    }

    /**
     * Track players who are holding the item
     */
    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        ItemStack newItem = player.getInventory().getItem(event.getNewSlot());

        // Remove player from tracking
        holdingPlayers.remove(player.getUniqueId());

        // Check if they're now holding our item
        if (newItem != null) {
            itemFactory.fromItemStack(newItem).ifPresent(item -> {
                if (item.getBaseItem() == this) {
                    holdingPlayers.add(player.getUniqueId());
                }
            });
        }
    }

    /**
     * Display particles for players holding the item
     */
    @UpdateEvent(delay = 500) // Every half-second
    public void displayParticles() {
        Iterator<UUID> iterator = holdingPlayers.iterator();
        while (iterator.hasNext()) {
            UUID uuid = iterator.next();
            Player player = Bukkit.getPlayer(uuid);

            if (player == null || !player.isOnline()) {
                iterator.remove();
                continue;
            }

            // Check if still holding the item
            boolean stillHolding = itemFactory.fromItemStack(player.getInventory().getItemInMainHand())
                    .map(item -> item.getBaseItem() == this)
                    .orElse(false);

            if (!stillHolding) {
                iterator.remove();
                continue;
            }

            // Display particles
            new ParticleBuilder(Particle.ENCHANTED_HIT)
                    .location(player.getLocation().add(0, 1, 0))
                    .offset(0.3f, 0.3f, 0.3f)
                    .count(3)
                    .speed(0)
                    .receivers(60)
                    .spawn();
        }
    }

    @Inject
    void registerRecipe(CraftingRecipeRegistry registry, ItemFactory itemFactory, ItemRegistry itemRegistry) {
        final ColossusFragment colossusFragment = itemRegistry.getItemByClass(ColossusFragment.class);
        final DurakHandle durakHandle = itemRegistry.getItemByClass(DurakHandle.class);
        final Runesteel.Billet runesteelBillet = itemRegistry.getItemByClass(Runesteel.Billet.class);
        if (registered) return;
        registered = true;
        String[] pattern = new String[] {
                "RCR",
                "RCR",
                " D "
        };
        final ShapedCraftingRecipe.Builder builder = new ShapedCraftingRecipe.Builder(this, pattern, itemFactory);
        builder.setIngredient('R', new RecipeIngredient(runesteelBillet, 1));
        builder.setIngredient('C', new RecipeIngredient(colossusFragment, 1));
        builder.setIngredient('D', new RecipeIngredient(durakHandle, 1));
        registry.registerRecipe(new NamespacedKey("champions", "giants_broadsword"), builder.build());
    }
} 