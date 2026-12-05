package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.core.imbuement.ImbuementRecipe;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeResult;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * The 3-to-1 Augment Crystal reroll at the Imbuement Pedestal: any three Augment Crystals, one of each placed,
 * become one item decided by {@link AugmentReroll}. Three identical crystals give their next tier; any other three
 * give the unidentified augment ("Augment: ???") of a rolled rarity, which the player identifies on right click.
 * Like the Mirror of Kalandra recipe, the real result is made from the placed items when the recipe runs;
 * {@link #previewResult()} only stands in for the recipe browser.
 * <p>
 * Before it runs, the pedestal shows the rarity floor and the odds of each rarity, and asks for a second click.
 */
public class AugmentRerollImbuementRecipe extends ImbuementRecipe {

    private final @NotNull SkillAugmentRegistry registry;
    private final @NotNull UnidentifiedAugments unidentified;
    private final @NotNull AugmentReroll reroll;
    private final @NotNull RandomGenerator random;

    public AugmentRerollImbuementRecipe(@NotNull ItemFactory itemFactory, @NotNull SkillAugmentRegistry registry,
                                        @NotNull UnidentifiedAugments unidentified, @NotNull RandomGenerator random) {
        super(itemFactory);
        this.registry = registry;
        this.unidentified = unidentified;
        this.reroll = registry.getReroll();
        this.random = random;
    }

    @Override
    public @NotNull ImbuementRecipeResult previewResult() {
        return new ImbuementRecipeResult(itemFactory.createPreview(representative()));
    }

    @Override
    public @NotNull ImbuementRecipeResult createResult() {
        // The real crystal is rolled from the placed items in createResult(List); this stays side-effect-free
        return previewResult();
    }

    /**
     * Makes the item the placed crystals give: the next tier for three identical crystals, otherwise the
     * unidentified augment of a rolled rarity. Which augment it is gets picked when it is identified.
     */
    @Override
    public @NotNull ItemInstance createResult(@NotNull List<ItemInstance> placedItems) {
        final List<SkillAugmentTier> inputs = inputs(placedItems);
        if (inputs == null || !reroll.accepts(inputs)) {
            throw new IllegalArgumentException("Not three Augment Crystals that reroll");
        }
        final AugmentReroll.Outcome upgrade = reroll.upgrade(inputs);
        if (upgrade != null) {
            return itemFactory.create(crystal(upgrade));
        }
        return itemFactory.create(unidentified.getItem(reroll.rollRarity(inputs, random)));
    }

    /**
     * Says the crystals are used up, then either the guaranteed upgrade, or that an unidentified augment comes out
     * with the rarity floor and the odds of each rarity.
     */
    @Override
    public @NotNull List<Component> getConfirmation(@NotNull List<ItemInstance> placedItems) {
        final List<SkillAugmentTier> inputs = inputs(placedItems);
        if (inputs == null || !reroll.accepts(inputs)) {
            return List.of();
        }
        final List<Component> lines = new ArrayList<>();
        lines.add(Translations.component("champions.augment.reroll.consumed", Component.text(AugmentReroll.INPUTS)));
        final AugmentReroll.Outcome upgrade = reroll.upgrade(inputs);
        if (upgrade != null) {
            final SkillAugmentTier result = crystal(upgrade).getTier();
            lines.add(Translations.component("champions.augment.reroll.upgrade",
                    result.getSocketedName().color(result.getRarity().getColor())));
            return lines;
        }
        lines.add(Translations.component("champions.augment.reroll.unidentified"));
        lines.add(Translations.component("champions.augment.reroll.floor", rarityName(reroll.floor(inputs))));
        final List<Component> odds = new ArrayList<>();
        for (Map.Entry<ItemRarity, Double> entry : reroll.odds(inputs).entrySet()) {
            odds.add(rarityName(entry.getKey())
                    .append(Component.text(" " + percent(entry.getValue()), NamedTextColor.GRAY)));
        }
        lines.add(Translations.component("champions.augment.reroll.odds",
                Component.join(JoinConfiguration.commas(true), odds)));
        return lines;
    }

    @Override
    public boolean matches(@NotNull Map<Integer, ItemStack> items) {
        final List<ItemInstance> instances = new ArrayList<>();
        for (ItemStack stack : items.values()) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            if (stack.getAmount() != 1) {
                return false;
            }
            final Optional<ItemInstance> instance = itemFactory.fromItemStack(stack);
            if (instance.isEmpty()) {
                return false;
            }
            instances.add(instance.get());
        }
        return matches(instances);
    }

    /**
     * @return whether {@code items} are exactly three Augment Crystals that make a reroll
     */
    public boolean matches(@NotNull List<ItemInstance> items) {
        final List<SkillAugmentTier> inputs = inputs(items);
        return inputs != null && reroll.accepts(inputs);
    }

    @Override
    public @NotNull Map<Integer, RecipeIngredient> getIngredients() {
        return Map.of(0, new RecipeIngredient(representative(), AugmentReroll.INPUTS));
    }

    /**
     * @return the augment tiers of the placed crystals, or null unless every placed item is an Augment Crystal
     */
    private static @Nullable List<SkillAugmentTier> inputs(@NotNull List<ItemInstance> items) {
        final List<SkillAugmentTier> inputs = new ArrayList<>(AugmentReroll.INPUTS);
        for (ItemInstance item : items) {
            if (item == null) {
                continue;
            }
            if (!(item.getBaseItem() instanceof AugmentCrystalItem crystal)) {
                return null;
            }
            inputs.add(crystal.getTier());
        }
        return inputs.size() == AugmentReroll.INPUTS ? inputs : null;
    }

    private @NotNull AugmentCrystalItem crystal(@NotNull AugmentReroll.Outcome outcome) {
        return registry.getCrystals(outcome.augment()).get(outcome.tier() - 1);
    }

    private @NotNull AugmentCrystalItem representative() {
        return registry.getCrystals().getFirst();
    }

    private static @NotNull Component rarityName(@NotNull ItemRarity rarity) {
        return Component.text(rarity.getName(), rarity.getColor());
    }

    static @NotNull String percent(double chance) {
        final double percent = chance * 100.0;
        if (percent > 0.0 && percent < 0.1) {
            return "<0.1%";
        }
        return String.format(Locale.ROOT, "%.1f%%", percent);
    }
}
