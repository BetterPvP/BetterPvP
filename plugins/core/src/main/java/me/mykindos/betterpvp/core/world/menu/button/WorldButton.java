package me.mykindos.betterpvp.core.world.menu.button;

import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacks;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.menu.button.DescriptionButton;
import me.mykindos.betterpvp.core.menu.impl.ConfirmationMenu;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.item.ClickActions;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.menu.GuiWorldManager;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

@Getter
public class WorldButton extends DescriptionButton {

    private final Core plugin;
    private final BPvPWorld world;
    private final ChatCallbacks chatCallbacks;
    private final WorldHandler worldHandler;

    public WorldButton(Core plugin, BPvPWorld world, ChatCallbacks chatCallbacks, WorldHandler worldHandler) {
        super(world::getDescription);
        this.plugin = plugin;
        this.world = world;
        this.chatCallbacks = chatCallbacks;
        this.worldHandler = worldHandler;
    }

    @Override
    public ItemProvider getItemProvider() {
        final ItemView.ItemViewBuilder builder = ItemView.of(super.getItemProvider().get()).toBuilder();
        if (world.isLoaded()) {
            builder.action(ClickActions.LEFT, Translations.component("core.menu.world.button.teleport.action"));
        }

        return builder.action(ClickActions.RIGHT, world.isLoaded()
                        ? Translations.component("core.menu.world.button.unload.action")
                        : Translations.component("core.menu.world.button.load.action"))
                .action(ClickActions.RIGHT_SHIFT, Translations.component("core.menu.world.button.delete.action"))
                .action(ClickActions.LEFT_SHIFT, Translations.component("core.menu.world.button.duplicate.action"))
                .build();
    }

    @Override
    public void handleClick(@NotNull ClickType clickType, @NotNull Player player, @NotNull InventoryClickEvent inventoryClickEvent) {
        if (clickType.isLeftClick()) {
            handleLeftClick(clickType, player);
        } else if (clickType.isRightClick()) {
            handleRightClick(clickType, player);
        }
    }

    private void handleLeftClick(ClickType clickType, Player player) {
        if (clickType.isShiftClick()) {
            duplicateWorld(player);
        } else if (world.isLoaded()) {
            teleportPlayer(player);
        }
    }

    private void handleRightClick(ClickType clickType, Player player) {
        if (clickType.isShiftClick()) {
            deleteWorldConfirmation(player);
        } else {
            toggleWorldLoad(player);
        }
    }

    private void duplicateWorld(Player player) {
        player.closeInventory();
        UtilMessage.message(player, "core.prefix.world", "core.world.enter_name");
        this.chatCallbacks.listen(player, message -> UtilServer.runTask(plugin, () -> {
            final String worldName = (message instanceof TextComponent textComponent) ? textComponent.content() : message.toString();
            if (isWorldNameValid(worldName, player)) {
                createDuplicateWorld(worldName, player);
            }
        }));
    }

    private boolean isWorldNameValid(String worldName, Player player) {
        final NamespacedKey namespace = NamespacedKey.fromString(worldName.toLowerCase().replace(" ", "_"));
        if (namespace == null) {
            UtilMessage.message(player, "core.prefix.world", "core.world.invalid_name");
            return false;
        }

        if (Bukkit.getWorld(worldName) != null || Bukkit.getWorld(Objects.requireNonNull(namespace)) != null) {
            UtilMessage.message(player, "core.prefix.world", "core.world.already_exists");
            return false;
        }

        return true;
    }

    private void createDuplicateWorld(String worldName, Player player) {
        UtilMessage.message(player, "core.prefix.world", "core.world.duplicating");
        final BPvPWorld newWorld = world.duplicate(worldName);
        newWorld.createWorld();
        UtilMessage.message(player, "core.prefix.world", "core.world.duplicated");
        SoundEffect.HIGH_PITCH_PLING.play(player);
        new GuiWorldManager(plugin, worldHandler, chatCallbacks, null).show(player);
    }

    private void teleportPlayer(Player player) {
        player.closeInventory();
        player.teleport(Objects.requireNonNull(world.getWorld()).getSpawnLocation());
        SoundEffect.HIGH_PITCH_PLING.play(player);
    }

    private void deleteWorldConfirmation(Player player) {
        new ConfirmationMenu("Are you sure you want to delete " + world.getName() + "?", success -> {
            player.closeInventory();
            if (Boolean.TRUE.equals(success)) {
                deleteWorld(player);
            } else {
                SoundEffect.LOW_PITCH_PLING.play(player);
            }
        }).show(player);
    }

    private void deleteWorld(Player player) {
        worldHandler.deleteWorld(world);
        SoundEffect.HIGH_PITCH_PLING.play(player);
        UtilMessage.message(player, "core.prefix.world", "core.world.deleted",
                Component.text(world.getName(), NamedTextColor.YELLOW));
    }

    private void toggleWorldLoad(Player player) {
        if (world.isLoaded()) {
            world.unloadWorld();
            SoundEffect.HIGH_PITCH_PLING.play(player);
            UtilMessage.message(player, "core.prefix.world", "core.world.unloaded",
                    Component.text(world.getName(), NamedTextColor.YELLOW));
            notifyWindows();
        } else {
            world.createWorld();
            SoundEffect.HIGH_PITCH_PLING.play(player);
            UtilMessage.message(player, "core.prefix.world", "core.world.loaded",
                    Component.text(world.getName(), NamedTextColor.YELLOW));
            notifyWindows();
        }
    }
}
