package me.mykindos.betterpvp.core.item.component.impl.uuid;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import lombok.CustomLog;
import lombok.Value;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Recognises unique items, and scans online players for two copies of one. Where the items go is followed by
 * {@link UuidInventoryListener}, {@link UuidWorldListener} and {@link UuidHolderListener}, through {@link UuidItemTrail}.
 */
@Singleton
@BPvPListener
@CustomLog
public class UUIDController implements Listener {

    private static final double UUID_CHECK_TIME_SECONDS = 120;

    private final ItemFactory itemFactory;
    private final ClientManager clientManager;
    private final UUIDManager uuidManager;
    private final Set<UUID> uuidSet = new HashSet<>();

    @Inject
    public UUIDController(ItemFactory itemFactory, ClientManager clientManager, UUIDManager uuidManager) {
        this.itemFactory = itemFactory;
        this.clientManager = clientManager;
        this.uuidManager = uuidManager;
    }

    /**
     * Reads the UUID item from the stack's own data. {@link UUIDManager} only holds the items this server has seen,
     * and an item minted on another server is recorded the first time it shows up here.
     */
    public Optional<UUIDItem> getUUIDItem(ItemStack itemStack) {
        if (itemStack == null || itemStack.getType().isAir()) {
            return Optional.empty();
        }
        final ItemInstance itemInstance = itemFactory.fromItemStack(itemStack).orElseThrow();
        final Optional<UUIDProperty> component = itemInstance.getComponent(UUIDProperty.class);
        if (component.isEmpty()) {
            return Optional.empty();
        }
        final UUID uuid = component.get().getUniqueId();
        final Optional<UUIDItem> known = uuidManager.getObject(uuid);
        if (known.isPresent()) {
            return known;
        }
        final NamespacedKey key = itemFactory.getItemRegistry().getKey(itemInstance.getBaseItem());
        if (key == null) {
            return Optional.empty();
        }
        final UUIDItem uuidItem = new UUIDItem(uuid, key.getNamespace(), key.getKey());
        uuidManager.addUuid(uuidItem);
        return Optional.of(uuidItem);
    }

    /**
     * Every UUID item the player carries, including the one on their cursor. Two copies of one item are two entries.
     */
    public List<UUIDEntry> getUUIDItems(Player player) {
        final List<UUIDEntry> entries = new ArrayList<>();
        for (ItemStack itemStack : player.getInventory()) {
            addUUIDItem(entries, itemStack);
        }
        addUUIDItem(entries, player.getItemOnCursor());
        return entries;
    }

    private void addUUIDItem(List<UUIDEntry> entries, @Nullable ItemStack itemStack) {
        if (itemStack == null) {
            return;
        }
        getUUIDItem(itemStack).ifPresent(item ->
                entries.add(new UUIDEntry(item, itemFactory.fromItemStack(itemStack).orElseThrow())));
    }

    @UpdateEvent(delay = (long) (1 * 1000 * UUID_CHECK_TIME_SECONDS))
    public void checkPlayers() {
        log.info("Checking Players for duplicate items").submit();
        uuidSet.clear();
        AtomicInteger duplicates = new AtomicInteger();
        for (Player player : Bukkit.getOnlinePlayers()) {
            final List<UUIDEntry> carried = getUUIDItems(player);
            for (ItemStack itemStack : player.getEnderChest()) {
                addUUIDItem(carried, itemStack);
            }
            carried.forEach(entry -> {
                final UUIDItem uuidItem = entry.getUuidItem();
                if (!uuidSet.add(uuidItem.getUuid())) {
                    Component component = Translations.component("core.item.uuid.duplicate_warning",
                                    Translations.component("core.item.uuid.duplicate_warning_label").color(NamedTextColor.RED))
                            .append(Component.text(player.getName(), NamedTextColor.YELLOW)
                                    .clickEvent(ClickEvent.runCommand("/search player " + player.getName()))
                                    .hoverEvent(HoverEvent.showText(Translations.component("core.item.uuid.search_by_player",
                                            Translations.component("core.item.uuid.click").color(NamedTextColor.WHITE)))))
                            .appendSpace()
                            .append(Component.text(uuidItem.getUuid().toString(), NamedTextColor.LIGHT_PURPLE)
                                    .clickEvent(ClickEvent.runCommand("/search item " + uuidItem.getUuid().toString()))
                                    .hoverEvent(HoverEvent.showText(Translations.component("core.item.uuid.search_by_uuid",
                                            Translations.component("core.item.uuid.click").color(NamedTextColor.WHITE)))))
                            .append(Translations.component("core.item.uuid.duplicate_identifier",
                                    Component.text(uuidItem.getIdentifier(), NamedTextColor.GREEN)));
                    clientManager.sendMessageToRank("Core", component, Rank.TRIAL_MOD);
                    log.info("Potential duplicate ({}) found in player {}", uuidItem.getUuid(), player.getUniqueId()).submit();
                    duplicates.getAndIncrement();
                }
            });
        }
        log.info("Checking {} players for UUIDItem duplicates, found {}", Bukkit.getOnlinePlayers().size(), duplicates.get()).submit();
    }

    /**
     * One physical UUID item stack and the item it is.
     */
    @Value
    public static class UUIDEntry {
        UUIDItem uuidItem;
        ItemInstance instance;
    }

}