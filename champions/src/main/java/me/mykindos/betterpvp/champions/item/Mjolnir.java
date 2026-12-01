package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.item.ability.Heavensplitter;
import me.mykindos.betterpvp.champions.item.ability.SkyforgedAscent;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.TooltipSpriteComponent;
import me.mykindos.betterpvp.core.item.config.Config;
import me.mykindos.betterpvp.core.item.impl.DurakHandle;
import me.mykindos.betterpvp.core.item.impl.Rope;
import me.mykindos.betterpvp.core.item.impl.StormInABottle;
import me.mykindos.betterpvp.core.item.impl.VoidglassCore;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import me.mykindos.betterpvp.core.metal.Runesteel;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import me.mykindos.betterpvp.core.recipe.crafting.CraftingRecipeRegistry;
import me.mykindos.betterpvp.core.recipe.crafting.ShapedCraftingRecipe;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@Singleton
@EqualsAndHashCode(callSuper = true)
@ItemKey("champions:mjolnir")
public class Mjolnir extends WeaponItem implements Reloadable {

    private transient boolean registered;
    @EqualsAndHashCode.Exclude
    private final SkyforgedAscent skyforgedAscent;
    @EqualsAndHashCode.Exclude
    private final Heavensplitter heavensplitter;
    @EqualsAndHashCode.Exclude
    private final Champions champions;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    Mjolnir(Champions champions, CooldownManager cooldownManager, ItemFactory itemFactory, EffectManager effectManager,
            ClientManager clientManager, DamageEventProcessor damageEventProcessor) {
        super(champions, translatableName("champions.item.mjolnir.name"), Item.model(Material.TRIDENT, "mjolnir"), ItemRarity.MYTHICAL, List.of(Group.MELEE, Group.RANGED));
        this.champions = champions;
        this.skyforgedAscent = new SkyforgedAscent(effectManager, cooldownManager, itemFactory, clientManager);
        this.heavensplitter = new Heavensplitter(this, itemFactory, damageEventProcessor);
        this.damageEventProcessor = damageEventProcessor;

        // Create and add the tilling tremor ability
        addBaseComponent(InteractionContainerComponent.builder()
                .root(InteractionInputs.THROW, skyforgedAscent)
                .root(InteractionInputs.SWAP_HAND, heavensplitter)
                .build());
        addBaseComponent(TooltipSpriteComponent.of("\uE00B"));
    }

    @Override
    public void reload() {
        super.reload();
        final Config config = Config.item(champions.getClass(), this);

        // Update the abilities with the new config values
        skyforgedAscent.setVelocity(config.getConfig("skyforged-ascent.velocity", 1.0, Double.class));
        skyforgedAscent.setCooldown(config.getConfig("skyforged-ascent.cooldown", 10.0, Double.class));
        skyforgedAscent.setSpeedAmplifier(config.getConfig("skyforged-ascent.speed-amplifier", 1, Integer.class));
        skyforgedAscent.setSpeedDuration(config.getConfig("skyforged-ascent.speed-duration", 10.0, Double.class));
        heavensplitter.setDamage(config.getConfig("heavensplitter.damage", 10.0, Double.class));
        heavensplitter.setHitbox((float) (double) config.getConfig("heavensplitter.hitbox", 1.6, Double.class));
        heavensplitter.setAirTime(config.getConfig("heavensplitter.air-time", 3.0, Double.class));
        heavensplitter.setVelocity(config.getConfig("heavensplitter.velocity", 1.0, Double.class));
        heavensplitter.setImpactVelocity(config.getConfig("heavensplitter.impact-velocity", 1.0, Double.class));
    }

    @Inject
    void registerRecipe(CraftingRecipeRegistry registry, ItemFactory itemFactory, ItemRegistry itemRegistry) {
        final Runesteel.BlockItem runesteelBlock = itemRegistry.getItemByClass(Runesteel.BlockItem.class);
        final StormInABottle stormInABottle = itemRegistry.getItemByClass(StormInABottle.class);
        final VoidglassCore voidglassCore = itemRegistry.getItemByClass(VoidglassCore.class);
        final Rope rope = itemRegistry.getItemByClass(Rope.class);
        final DurakHandle durakHandle = itemRegistry.getItemByClass(DurakHandle.class);
        if (registered) return;
        registered = true;
        String[] pattern = new String[] {
                "BBB",
                "BRB",
                "SDV"
        };
        final ShapedCraftingRecipe.Builder builder = new ShapedCraftingRecipe.Builder(this, pattern, itemFactory);
        builder.setIngredient('B', new RecipeIngredient(runesteelBlock, 1));
        builder.setIngredient('R', new RecipeIngredient(rope, 1));
        builder.setIngredient('S', new RecipeIngredient(stormInABottle, 1));
        builder.setIngredient('D', new RecipeIngredient(durakHandle, 1));
        builder.setIngredient('V', new RecipeIngredient(voidglassCore, 1));
        registry.registerRecipe(new NamespacedKey("champions", "mjolnir"), builder.build());
    }
}
