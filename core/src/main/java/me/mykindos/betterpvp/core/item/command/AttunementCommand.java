package me.mykindos.betterpvp.core.item.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.BoolArgumentType;
import java.util.Optional;
import java.util.function.UnaryOperator;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.attunement.GuiAttunement;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Admin command to attune or unattune items.
 * <ul>
 *     <li>{@code /attune} opens the attunement menu</li>
 *     <li>{@code /attune set <true|false> [--all]} sets the attuned state of the held item, or every item</li>
 *     <li>{@code /attune toggle [--all]} flips the attuned state of the held item, or every item</li>
 * </ul>
 */
@Singleton
public class AttunementCommand extends BrigadierCommand {

    private final CommandArgument<Boolean> attuned = CommandArgument.of("attuned", BoolArgumentType::bool);

    private static final String PREFIX = "core.prefix.attunement";
    private static final String ALL = "--all";

    private final ItemFactory itemFactory;
    private final RuneSlotDistributionRegistry runeSlotRegistry;

    @Inject
    public AttunementCommand(ClientManager clientManager, ItemFactory itemFactory, RuneSlotDistributionRegistry runeSlotRegistry) {
        super(clientManager, "attune", "core.command.attunement.description");
        this.itemFactory = itemFactory;
        this.runeSlotRegistry = runeSlotRegistry;
        playerOnly(this::openMenu);
        playerOnly(input -> apply(input, false, attuned -> !attuned), literal("toggle"));
        playerOnly(input -> apply(input, true, attuned -> !attuned), literal("toggle"), literal(ALL));
        playerOnly(input -> apply(input, false, attuned -> input.get(this.attuned)), literal("set"), attuned);
        playerOnly(input -> apply(input, true, attuned -> input.get(this.attuned)), literal("set"), attuned, literal(ALL));
    }

    private void openMenu(PlayerInput input) {
        final Player player = input.player();
        new GuiAttunement(player, itemFactory, runeSlotRegistry).show(player);
    }

    private void apply(PlayerInput input, boolean all, UnaryOperator<Boolean> change) {
        final Player player = input.player();
        if (all) {
            applyToInventory(player, change);
            return;
        }
        final ItemStack held = player.getInventory().getItemInMainHand();
        if (held.getType().isAir()) {
            UtilMessage.message(player, PREFIX, "core.command.attune.holding_item");
            return;
        }
        final Optional<ItemInstance> instance = itemFactory.fromItemStack(held);
        if (instance.isEmpty()) {
            UtilMessage.message(player, PREFIX, "core.command.attune.read_error");
            return;
        }
        final Optional<PurityComponent> purity = instance.get().getComponent(PurityComponent.class);
        if (purity.isEmpty()) {
            UtilMessage.message(player, PREFIX, "core.command.attune.no_purity");
            return;
        }
        final boolean attuned = change.apply(purity.get().isAttuned());
        player.getInventory().setItemInMainHand(instance.get().withComponent(purity.get().withAttuned(attuned)).createItemStack());
        UtilMessage.message(player, PREFIX, "core.command.attune.success",
                Translations.component(attuned ? "core.command.attune.state.attuned" : "core.command.attune.state.unattuned")
                        .color(NamedTextColor.YELLOW));
    }

    private void applyToInventory(Player player, UnaryOperator<Boolean> change) {
        int processed = 0;
        final ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            final ItemStack item = contents[slot];
            if (item == null || item.getType().isAir()) {
                continue;
            }
            final Optional<ItemInstance> instance = itemFactory.fromItemStack(item);
            final Optional<PurityComponent> purity = instance.flatMap(found -> found.getComponent(PurityComponent.class));
            if (purity.isEmpty()) {
                continue;
            }
            final PurityComponent changed = purity.get().withAttuned(change.apply(purity.get().isAttuned()));
            player.getInventory().setItem(slot, instance.get().withComponent(changed).createItemStack());
            processed++;
        }
        if (processed == 0) {
            UtilMessage.message(player, PREFIX, "core.command.attune.no_purity_found");
        } else {
            UtilMessage.message(player, PREFIX, "core.command.attune.processed", processed);
        }
    }
}
