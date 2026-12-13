package me.mykindos.betterpvp.progression.profession.woodcutting.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilInventory;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.treecompactor.TreeCompactor;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@CustomLog
@Singleton
public class TreeCompactorCommand extends Command {

    private final ProfessionProfileManager professionProfileManager;
    private final TreeCompactor treeCompactor;
    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;
    private final CooldownManager cooldownManager;

    public static String TREE_COMPACTOR = "Tree Compactor";

    public final static List<String> LOG_TYPES = List.of(
            "Oak", "Birch", "Dark_Oak", "Jungle", "Mangrove",
            "Acacia", "Spruce", "Cherry", "Pale_Oak", "All"
    );

    @Inject
    public TreeCompactorCommand(ProfessionProfileManager professionProfileManager, TreeCompactor treeCompactor, ItemRegistry itemRegistry, ItemFactory itemFactory, CooldownManager cooldownManager) {
        this.professionProfileManager = professionProfileManager;
        this.treeCompactor = treeCompactor;
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
        this.cooldownManager = cooldownManager;
    }

    @Override
    public @NotNull String getName() {
        return "treecompactor";
    }

    @Override
    public @NotNull String getDescription() {
        return "Compactor your logs!!!";
    }

    @Override
    public String getArgumentType(int arg) {
        return (arg == 1) ? "LOG_TYPES" : ArgumentType.NONE.name();
    }

    @Override
    public List<String> processTabComplete(CommandSender sender, String[] args) {
        List<String> tabCompletions = new ArrayList<>();

        if (args.length == 0) return super.processTabComplete(sender, args);

        if (getArgumentType(args.length).equals("LOG_TYPES")) {
            tabCompletions.addAll(LOG_TYPES);
        }

        tabCompletions.addAll(super.processTabComplete(sender, args));
        return tabCompletions;
    }

    public Component getUsage() {
        return Translations.component("progression.command.treecompactor.usage",
                Component.text("Usage", NamedTextColor.YELLOW),
                Component.text("treecompactor <logType>", NamedTextColor.GREEN));
    }

    /**
     * Turns a <code>logType</code> (in the form of a String) into its corresponding {@link Material}.
     *
     * @param logType       the log type to convert to a {@link Material}
     * @param ignoreAllType If this is false, then the 'All' logType will return the AIR Material, else it will be ignored
     * @return the corresponding {@link Material} converted from the logType
     */
    private @Nullable Material logTypeToMaterial(@NotNull String logType, boolean ignoreAllType) {
        boolean isThisLogTypeTheAllType = logType.equalsIgnoreCase("All");
        if (ignoreAllType && isThisLogTypeTheAllType) return null;

        String logStringMaterial = logType.toUpperCase() + "_LOG";
        return (isThisLogTypeTheAllType) ? Material.AIR : Material.getMaterial(logStringMaterial);
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (player.getGameMode() == GameMode.CREATIVE) {
            final BaseItem compactedLog = getCompactedLog();
            final @NotNull ItemStack result = itemFactory.create(compactedLog).createItemStack();
            result.setAmount(64);
            player.getInventory().addItem(result);
            UtilMessage.message(player, "core.prefix.treecompactor", "progression.command.treecompactor.creative-logs");
            return;
        }

        professionProfileManager.getObject(player.getUniqueId().toString()).ifPresent(profile -> {

            int skillLevel = treeCompactor.getSkillLevel(profile);
            if (skillLevel <= 0) {
                UtilMessage.message(player, "core.prefix.treecompactor", "progression.command.treecompactor.not-unlocked",
                        Component.text("/woodcutting", NamedTextColor.GREEN));
                return;
            }

            // Only 1 argument is acceptable
            if (args.length != 1) {
                UtilMessage.message(player, "core.prefix.command", getUsage());
                return;
            }

            String inputtedLogType = args[0];
            @Nullable Material inputtedLogTypeAsMaterial = logTypeToMaterial(inputtedLogType, false);


            if (inputtedLogTypeAsMaterial == null) {
                UtilMessage.message(player, "core.prefix.treecompactor", "progression.command.treecompactor.unknown-log-type",
                        Component.text(inputtedLogType, NamedTextColor.WHITE));
                return;
            }

            if (!cooldownManager.use(player, TREE_COMPACTOR, treeCompactor.getCooldown(), true, false)) {
                // Cooldown manager will already send a msg
                return;
            }

            List<Material> logTypesToCompact;
            if (inputtedLogTypeAsMaterial.equals(Material.AIR)) {
                logTypesToCompact = LOG_TYPES.stream()
                        .map(logType -> logTypeToMaterial(logType, true))
                        .filter(Objects::nonNull)
                        .toList();
            } else {
                logTypesToCompact = List.of(inputtedLogTypeAsMaterial);
            }

            int logsAfterCompaction = 0;

            for (Material logMaterial : logTypesToCompact) {
                while (UtilInventory.contains(player, logMaterial, 64)) {
                    if (UtilInventory.remove(player, logMaterial, 64)) {
                        final BaseItem compactedLog = getCompactedLog();
                        final ItemInstance itemInstance = itemFactory.create(compactedLog);
                        player.getInventory().addItem(itemInstance.createItemStack());
                        logsAfterCompaction++;
                    }
                }
            }

            UtilMessage.message(player, "core.prefix.treecompactor", "progression.command.treecompactor.compacted",
                    Component.text(logsAfterCompaction + "x", NamedTextColor.GREEN));

            if (logsAfterCompaction == 0) cooldownManager.removeCooldown(player, TREE_COMPACTOR, true);

            log.info("{} compacted {}x logs.", player.getName(), logsAfterCompaction)
                    .addClientContext(player).addLocationContext(player.getLocation()).submit();
        });
    }

    private @NotNull BaseItem getCompactedLog() {
        final NamespacedKey key = new NamespacedKey("progression", "compacted_log");
        return Objects.requireNonNull(itemRegistry.getItem(key));
    }
}
