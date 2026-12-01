package me.mykindos.betterpvp.core.item.remapper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.item.HashedStack;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientCreativeInventoryAction;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetCursorItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.cutscene.CutsceneManager;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.pagination.LorePageService;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.bukkit.GameMode;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@BPvPListener
@Singleton
@PluginAdapter("packetevents")
public class ItemPacketRemapper implements PacketListener, Listener {

    private final Core core;
    private final Provider<CutsceneManager> cutscenes;
    private final ItemFactory itemFactory;
    private final LorePageService lorePageService;

    @Inject
    ItemPacketRemapper(Core core, ItemFactory itemFactory, LorePageService lorePageService,
                       Provider<CutsceneManager> cutscenes) {
        this.core = core;
        this.cutscenes = cutscenes;
        this.itemFactory = itemFactory;
        this.lorePageService = lorePageService;
        PacketEvents.getAPI().getEventManager().registerListener(this, PacketListenerPriority.LOW);
    }

    @EventHandler
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        // A gamemode change does not resend the inventory, so the client keeps the views it was last sent.
        // Those are now stale: entering creative they lack the embedded canonical bytes (the first edit would
        // strip a custom item to a vanilla fallback), and leaving creative they're missing the cosmetics
        // (hats / role placeholders) that we suppress in creative. Resend next tick - once the new gamemode
        // has actually applied - so every remapper re-renders each item for the correct mode.
        final Player player = event.getPlayer();
        UtilServer.runTaskLater(core, player::updateInventory, 1L);
    }

    // Map to
    @Override
    public void onPacketSend(PacketSendEvent event) {
        final PacketTypeCommon type = event.getPacketType();
        switch (type) {
            case PacketType.Play.Server.WINDOW_ITEMS -> this.onWindowItems(event);
            case PacketType.Play.Server.SET_SLOT -> this.onSetSlot(event);
            case PacketType.Play.Server.SET_PLAYER_INVENTORY -> this.onSetPlayerInventory(event);
            case PacketType.Play.Server.SET_CURSOR_ITEM -> this.onSetCursorItem(event);
            case PacketType.Play.Server.ENTITY_EQUIPMENT -> this.onEntityEquipment(event);
            case PacketType.Play.Server.COLLECT_ITEM -> this.onCollectItem(event);
            //case PacketType.Play.Server.ENTITY_METADATA -> //this.onEntityMetadata(event);
            default -> { }
        }
    }

    // Map from
    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        final PacketTypeCommon type = event.getPacketType();
        switch (type) {
            case PacketType.Play.Client.CLICK_WINDOW -> this.onWindowClick(event);
            case PacketType.Play.Client.CREATIVE_INVENTORY_ACTION -> this.onCreativeAction(event);
            default -> { }
        }
    }

    private void onCreativeAction(PacketReceiveEvent event) {
        final WrapperPlayClientCreativeInventoryAction packet = new WrapperPlayClientCreativeInventoryAction(event);
        final ItemStack stack = packet.getItemStack();
        if (stack.isEmpty()) {
            return;
        }

        // Creative players are sent their real items (see mapTo), so the echo is already canonical and this is
        // a lossless round-trip. Normalizing also tidies up items dragged in fresh from the creative palette.
        final org.bukkit.inventory.ItemStack incoming = SpigotConversionUtil.toBukkitItemStack(stack);
        itemFactory.convertItemStack(incoming)
                .ifPresent(itemStack -> packet.setItemStack(SpigotConversionUtil.fromBukkitItemStack(itemStack)));
    }

    private void onCollectItem(PacketSendEvent event) {
//        final WrapperPlayServerCollectItem packet = new WrapperPlayServerCollectItem(event);
//        packet.setItem(mapTo(packet.getItem()));
    }

    private void onWindowClick(PacketReceiveEvent event) {
        final WrapperPlayClientClickWindow packet = new WrapperPlayClientClickWindow(event);
        final Player player = event.getPlayer();

        // Stops duplication
        if (packet.getCarriedItemStack().isEmpty()) {
            final ItemStack carried = getItem(player, packet.getWindowId(), -100);
            if (carried == null) {
                return;
            }

            packet.setCarriedHashedStack(HashedStack.fromItemStack(mapFrom(carried)));
        }

        final Optional<Map<Integer, ItemStack>> slotsOpt = packet.getSlots();
        if (slotsOpt.isEmpty()) {
            return;
        }

        final Map<Integer, ItemStack> slots = slotsOpt.get();
        final Map<Integer, Optional<HashedStack>> hashed = new HashMap<>();
        for (Map.Entry<Integer, ItemStack> entry : slots.entrySet()) {
            if (entry.getValue() == null) continue;
            final ItemStack slot = mapFrom(entry.getValue());
            hashed.put(entry.getKey(), Optional.of(HashedStack.fromItemStack(slot)));
        }

        packet.setHashedSlots(hashed);
    }

    private void onEntityEquipment(PacketSendEvent event) {
        final WrapperPlayServerEntityEquipment packet;
        try {
            packet = new WrapperPlayServerEntityEquipment(event);
        } catch (Exception e) {
            // Buffer already consumed by another handler in the pipeline
            return;
        }
        final Player viewer = event.getPlayer() instanceof Player player ? player : null;
        for (Equipment equipment : packet.getEquipment()) {
            equipment.setItem(mapTo(equipment.getItem(), viewer));
        }
    }

    private void onSetCursorItem(PacketSendEvent event) {
        final WrapperPlayServerSetCursorItem packet = new WrapperPlayServerSetCursorItem(event);
        final Player viewer = event.getPlayer() instanceof Player player ? player : null;
        packet.setStack(mapTo(packet.getStack(), viewer));
    }

    private void onSetPlayerInventory(PacketSendEvent event) {
        final WrapperPlayServerSetPlayerInventory packet = new WrapperPlayServerSetPlayerInventory(event);
        final Player viewer = event.getPlayer() instanceof Player player ? player : null;
        if (viewer != null && cutscenes.get().isWatching(viewer)) {
            packet.setStack(ItemStack.EMPTY);
            return;
        }
        packet.setStack(mapTo(packet.getStack(), viewer));
    }

    private void onWindowItems(PacketSendEvent event) {
        final WrapperPlayServerWindowItems packet;
        try {
            packet = new WrapperPlayServerWindowItems(event);
        } catch (Exception e) {
            return;
        }
        final Player viewer = event.getPlayer() instanceof Player player ? player : null;
        // A cutscene viewer is shown an empty inventory for the length of the session, so the hotbar the survival
        // body brings back to answer a question with does not put their gear on screen mid-shot. Suppressed here
        // rather than by emptying the inventory, because nothing that is never moved can be lost: a crash costs the
        // view and never the items, and there is no restore step to get wrong. Only their own window is touched.
        if (viewer != null && packet.getWindowId() == 0
                && cutscenes.get().isWatching(viewer)) {
            packet.setItems(new ArrayList<>(Collections.nCopies(packet.getItems().size(), ItemStack.EMPTY)));
            packet.setCarriedItem(ItemStack.EMPTY);
            return;
        }
        final List<ItemStack> items = packet.getItems().stream()
                        .map(item -> mapTo(item, viewer))
                        .toList();
        packet.setItems(new ArrayList<>(items));
        packet.setCarriedItem(mapTo(packet.getCarriedItem().orElse(null), viewer));
    }

    private void onSetSlot(PacketSendEvent event) {
        final WrapperPlayServerSetSlot packet;
        try {
            packet = new WrapperPlayServerSetSlot(event);
        } catch (Exception e) {
            return;
        }

        final Player viewer = event.getPlayer() instanceof Player player ? player : null;
        if (viewer != null && (packet.getWindowId() == 0 || packet.getWindowId() == -2)
                && cutscenes.get().isWatching(viewer)) {
            packet.setItem(ItemStack.EMPTY);
            return;
        }
        packet.setItem(mapTo(packet.getItem(), viewer));
    }

    /**
     * Maps an outgoing protocol item into what the recipient should actually see:
     * <ol>
     *   <li>bare custom items (no name/lore yet) are expanded into their rendered view for the lore page the
     *       recipient is viewing, and</li>
     *   <li>any translatable name/lore is resolved server-side into the recipient's locale.</li>
     * </ol>
     * The canonical/stored stack is never mutated; only the outgoing packet copy is changed, and only when
     * something actually needs rendering.
     */
    private ItemStack mapTo(ItemStack protocolItemStack, Player viewer) {
        if (protocolItemStack == null) return null;

        final Locale locale = viewer != null ? viewer.locale() : Locale.ENGLISH;

        try {
            final org.bukkit.inventory.ItemStack previous = SpigotConversionUtil.toBukkitItemStack(protocolItemStack);
            if (previous.isEmpty()) {
                return protocolItemStack;
            }

            // Items that already carry a name/lore (menu items, already-expanded items) only need their
            // translatable components resolved into the recipient's locale.
            if (previous.hasItemMeta() && (previous.getItemMeta().hasLore() || previous.getItemMeta().hasDisplayName())) {
                final org.bukkit.inventory.ItemStack localized = Translations.renderItemStack(previous, locale);
                if (localized == previous) {
                    return protocolItemStack; // nothing translatable to resolve
                }
                return SpigotConversionUtil.fromBukkitItemStack(localized);
            }

            // Creative is a source-of-truth gamemode: the player's own inventory echoes back whatever we send
            // and the server stores it verbatim, so a styled view would round-trip and overwrite the canonical
            // item (breaking it, or vanishing on click). Send creative players their real item instead. Menus
            // (already-named items) take the branch above and keep the styled view; survival is unaffected.
            if (viewer != null && viewer.getGameMode() == GameMode.CREATIVE) {
                return protocolItemStack;
            }

            // Bare custom items: expand into their (unresolved) view, then localize for the recipient.
            final Optional<ItemInstance> itemOpt = itemFactory.fromItemStack(previous.clone());
            if (itemOpt.isEmpty()) {
                return protocolItemStack;
            }
            // Expand into the view for the lore page this specific viewer is looking at (defaults to most
            // relevant), then localize that (unresolved) view into the recipient's locale.
            final Integer page = viewer != null ? lorePageService.resolve(viewer.getUniqueId(), itemOpt.get()) : null;
            final org.bukkit.inventory.ItemStack view = itemOpt.get().getView().get(null, page);
            final org.bukkit.inventory.ItemStack result = Translations.renderItemStack(view, locale);
            return SpigotConversionUtil.fromBukkitItemStack(result);
        } catch (Exception e) {
            return protocolItemStack;
        }
    }

    private ItemStack mapFrom(ItemStack protocolItemStack) {
        return protocolItemStack;
//    TODO: future version updates will allow us to read hashed items
//
//        final org.bukkit.inventory.ItemStack bukkitItemStack = SpigotConversionUtil.toBukkitItemStack(protocolItemStack);
//        final PersistentDataContainerView pdc = bukkitItemStack.getPersistentDataContainer();
//        System.out.println("In: " + bukkitItemStack.toString());
//        if (!pdc.has(DATA_KEY, PersistentDataType.BYTE_ARRAY)) {
//            return protocolItemStack; // Not a custom item
//        }
//
//
//
//        byte[] bytes = pdc.get(DATA_KEY, PersistentDataType.BYTE_ARRAY);
//        if (bytes == null) {
//            return protocolItemStack; // Not a custom item
//        }
//
//        final org.bukkit.inventory.ItemStack result = org.bukkit.inventory.ItemStack.deserializeBytes(bytes);
//        return SpigotConversionUtil.fromBukkitItemStack(result);
    }

    private AbstractContainerMenu getWindow(Player player, int id) {
        final ServerPlayer netPlayer = ((CraftPlayer) player).getHandle();
        if (id == -2 || netPlayer.inventoryMenu.containerId == id) {
            return netPlayer.inventoryMenu;
        }

        final AbstractContainerMenu containerMenu = netPlayer.containerMenu;
        if (containerMenu == null) {
            return null;
        }

        if (containerMenu.containerId != id) {
            return null;
        }

        return containerMenu;
    }

    private ItemStack getItem(Player player, int windowId, int slot) {
        final AbstractContainerMenu window = getWindow(player, windowId);
        if (window == null) {
            return null;
        }

        net.minecraft.world.item.ItemStack netStack = slot == -100
                ? window.getCarried()
                : window.getSlot(slot).getItem();
        try {
            return SpigotConversionUtil.fromBukkitItemStack(CraftItemStack.asBukkitCopy(netStack));
        } catch (Exception e) {
            return ItemStack.EMPTY;
        }
    }

}
