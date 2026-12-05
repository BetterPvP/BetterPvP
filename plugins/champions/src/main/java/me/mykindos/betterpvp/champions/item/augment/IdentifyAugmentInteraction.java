package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.core.interaction.AbstractInteraction;
import me.mykindos.betterpvp.core.interaction.DisplayedInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.actor.PlayerInteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Right clicking an {@link UnidentifiedAugmentItem}: swaps one of the held stack for a random Augment Crystal of its
 * rarity. {@link UnidentifiedAugments#identify} uses the item up itself, only once a crystal is rolled, so a rarity
 * with no augments keeps the item.
 */
final class IdentifyAugmentInteraction extends AbstractInteraction implements DisplayedInteraction {

    private final @NotNull ItemRarity rarity;
    private final @NotNull UnidentifiedAugments augments;

    IdentifyAugmentInteraction(@NotNull ItemRarity rarity, @NotNull UnidentifiedAugments augments) {
        super("Identify Augment");
        this.rarity = rarity;
        this.augments = augments;
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Translations.component("champions.ability.identify-augment.name");
    }

    @Override
    public @NotNull Component getDisplayDescription() {
        return Translations.component("champions.ability.identify-augment.description");
    }

    @Override
    protected @NotNull InteractionResult doExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                   @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
        if (!(actor instanceof PlayerInteractionActor playerActor)) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }
        return augments.identify(playerActor.getPlayer(), rarity).isPresent()
                ? InteractionResult.Success.ADVANCE
                : new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
    }
}
