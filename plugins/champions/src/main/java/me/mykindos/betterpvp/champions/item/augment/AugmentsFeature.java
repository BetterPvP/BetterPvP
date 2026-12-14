package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.NamespacedKey;

import java.util.Collection;
import java.util.List;
import java.util.Random;

/**
 * Skill augments: the launch Augment Crystals, their 3-to-1 reroll at the Imbuement Pedestal, the unidentified
 * augment of each rarity that identifies into a crystal, the {@code /augments} staff command that hands them out, and
 * {@code /augmentsockets} to edit what an item holds.
 */
public final class AugmentsFeature implements Feature {

    /** The key of the 3-to-1 Augment Crystal reroll recipe. */
    public static final NamespacedKey REROLL_RECIPE = new NamespacedKey(SkillAugment.NAMESPACE, "augment_crystal_reroll");

    private final SkillAugmentRegistry registry;
    private final AugmentsReload reload;
    private final UnidentifiedAugments unidentified;
    private final AugmentsCommand command;
    private final AugmentSocketsCommand socketsCommand;
    private final ImbuementRecipeRegistry imbuementRecipes;
    private final ItemFactory itemFactory;

    @Inject
    AugmentsFeature(SkillAugmentRegistry registry, AugmentsReload reload, UnidentifiedAugments unidentified,
                    AugmentsCommand command, AugmentSocketsCommand socketsCommand,
                    ImbuementRecipeRegistry imbuementRecipes, ItemFactory itemFactory) {
        this.registry = registry;
        this.reload = reload;
        this.unidentified = unidentified;
        this.command = command;
        this.socketsCommand = socketsCommand;
        this.imbuementRecipes = imbuementRecipes;
        this.itemFactory = itemFactory;
    }

    @Override
    public Collection<Command> commands() {
        return List.of(command, socketsCommand);
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(reload);
    }

    @Override
    public void enable() {
        registry.registerLaunchAugments();
        unidentified.register();
        imbuementRecipes.registerRecipe(REROLL_RECIPE,
                new AugmentRerollImbuementRecipe(itemFactory, registry, unidentified, new Random()));
    }

}
