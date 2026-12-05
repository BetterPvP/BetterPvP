package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * {@code /augments <player> [augment]}: gives a player one Augment Crystal of every tier, of every augment or of the
 * one named.
 */
@Singleton
@CustomLog
public class AugmentsCommand extends Command {

    private final SkillAugmentRegistry registry;
    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;

    @Inject
    AugmentsCommand(SkillAugmentRegistry registry, ItemRegistry itemRegistry, ItemFactory itemFactory) {
        this.registry = registry;
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
    }

    @Override
    public String getName() {
        return "augments";
    }

    @Override
    public String getDescription() {
        return "champions.command.augments.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length < 1) {
            UtilMessage.message(player, "core.prefix.command", usage());
            return;
        }

        final Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            UtilMessage.message(player, "core.prefix.command", "champions.command.augments.invalid-player",
                    Component.text(args[0], NamedTextColor.YELLOW));
            return;
        }

        final List<AugmentCrystalItem> crystals;
        if (args.length >= 2) {
            final Optional<SkillAugment> augment = registry.getAugment(args[1]);
            if (augment.isEmpty()) {
                UtilMessage.message(player, "core.prefix.command", "champions.command.augments.invalid-augment",
                        Component.text(args[1], NamedTextColor.YELLOW));
                return;
            }
            crystals = registry.getCrystals(augment.get());
        } else {
            crystals = registry.getCrystals();
        }

        for (AugmentCrystalItem crystal : crystals) {
            final ItemInstance item = itemFactory.create(crystal);
            item.getComponent(UUIDProperty.class).ifPresent(uuidProperty ->
                    log.info("{} spawned and gave ({}) to {}", player.getName(), uuidProperty.getUniqueId(),
                                    target.getName())
                            .setAction("ITEM_SPAWN")
                            .addClientContext(player)
                            .addClientContext(target, true)
                            .addItemContext(itemRegistry, item)
                            .submit());
            target.getInventory().addItem(item.createItemStack()).values()
                    .forEach(leftover -> target.getWorld().dropItemNaturally(target.getLocation(), leftover));
        }
        UtilMessage.message(player, "core.prefix.command", "champions.command.augments.given",
                Component.text(crystals.size(), NamedTextColor.GREEN),
                Component.text(target.getName(), NamedTextColor.YELLOW));
        warnUnimplemented(player, crystals);
    }

    /**
     * Staff may hand out crystals players can't get, whose behaviour isn't in the game yet; they do nothing and the
     * pedestal refuses them, so say which.
     */
    private void warnUnimplemented(Player player, List<AugmentCrystalItem> crystals) {
        final List<Component> unimplemented = crystals.stream()
                .map(AugmentCrystalItem::getTier)
                .filter(tier -> !tier.isImplemented())
                .map(SkillAugmentTier::getAugment)
                .distinct()
                .map(augment -> augment.displayName().color(NamedTextColor.YELLOW))
                .toList();
        if (!unimplemented.isEmpty()) {
            UtilMessage.message(player, "core.prefix.command", "champions.command.augments.unimplemented",
                    Component.join(JoinConfiguration.commas(true), unimplemented));
        }
    }

    private Component usage() {
        return Translations.component("champions.command.augments.usage").color(NamedTextColor.GREEN);
    }

    @Override
    public String getArgumentType(int arg) {
        return arg == 1 ? ArgumentType.PLAYER.name() : ArgumentType.NONE.name();
    }

    @Override
    public List<String> processTabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            final String typed = args[1].toLowerCase(Locale.ROOT);
            return registry.getAugments().stream()
                    .map(SkillAugment::getId)
                    .filter(id -> id.startsWith(typed))
                    .toList();
        }
        return super.processTabComplete(sender, args);
    }

}
