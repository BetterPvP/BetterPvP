package me.mykindos.betterpvp.clans.clans.listeners;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.EnergyItem;
import me.mykindos.betterpvp.clans.clans.events.ClanGainEnergyEvent;
import me.mykindos.betterpvp.clans.clans.events.EnergyCheckEvent;
import me.mykindos.betterpvp.clans.clans.loot.ClanEnergyLoot;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.config.Config;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.loot.event.LootAwardedEvent;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.display.TimedDisplayObject;
import me.mykindos.betterpvp.core.utilities.model.display.bossbar.BossBarColor;
import me.mykindos.betterpvp.core.utilities.model.display.bossbar.BossBarData;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Optional;
import java.util.OptionalInt;

@BPvPListener
@Singleton
public class ClanEnergyListener extends ClanListener {

    private final Clans clans;
    private final BlockTagManager blockTagManager;
    private final EffectManager effectManager;
    private final ClanEnergyDrain drain;

    @Inject
    @Config(path = "clans.energy.enabled", defaultValue = "true")
    private boolean enabled;
    @Inject
    @Config(path = "clans.energy.energyWarnLevel", defaultValue = "30.0")
    private double energyWarnLevel;

    @Inject
    @Config(path = "fields.blocks.energy.minEnergy", defaultValue = "25")
    private int minEnergy;

    @Inject
    @Config(path = "fields.blocks.energy.maxEnergy", defaultValue = "50")
    private int maxEnergy;

    @Inject
    ClanEnergyListener(Clans clans, ClanManager clanManager, ClientManager clientManager, BlockTagManager blockTagManager,
                       EffectManager effectManager, ClanEnergyDrain drain) {
        super(clanManager, clientManager);
        this.clans = clans;
        this.blockTagManager = blockTagManager;
        this.effectManager = effectManager;
        this.drain = drain;
    }

    @UpdateEvent(delay = 300 * 1000, isAsync = true)
    public void checkEnergy() {
        if (!enabled) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            final Optional<Clan> clanOpt = this.clanManager.getClanByPlayer(player);
            if (clanOpt.isEmpty()) {
                continue;
            }

            final Clan clan = clanOpt.get();

            UtilServer.runTaskLater(clans, () -> UtilServer.callEvent(new EnergyCheckEvent(player, clan)), 5);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnergyCheck(EnergyCheckEvent event) {
        if (!enabled) return;
        Clan clan = event.getClan();
        if (clan.getEnergyDuration() >= energyWarnLevel * 1000 * 60) {
            return;
        }

        Player player = event.getPlayer();
        Component title = Component.text("CLAN ENERGY LOW", NamedTextColor.RED);
        Component subTitle = Component.text("Time Remaining: ", NamedTextColor.YELLOW)
                .append(Component.text(clan.getEnergyTimeRemaining(), NamedTextColor.GREEN));
        player.showTitle(Title.title(title, subTitle));
        UtilMessage.message(player, "core.prefix.clans", title);
        UtilMessage.message(player, "core.prefix.clans", subTitle);
    }

    @UpdateEvent(delay = 60_000 * 5)
    public void processClanEnergy() {
        if (!enabled) return;
        drain.drain(System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockPickup(InventoryPickupItemEvent event) {
        final PersistentDataContainer pdc = event.getItem().getItemStack().getItemMeta().getPersistentDataContainer();
        if (!pdc.has(ClansNamespacedKeys.ENERGY_AMOUNT, PersistentDataType.INTEGER)
                || !pdc.has(ClansNamespacedKeys.AUTO_DEPOSIT, PersistentDataType.BOOLEAN)) {
            return; // Not an auto-deposit energy-shard
        }

        // Remove auto-deposit energy shards from being picked up by blocks
        event.setCancelled(true);
    }


    @EventHandler(priority = EventPriority.LOWEST)
    public void onItemPickup(EntityPickupItemEvent event) {
        final OptionalInt energyOpt = EnergyItem.getEnergyAmount(event.getItem().getItemStack(), true);
        if (energyOpt.isEmpty()) {
            return;
        }

        final LivingEntity entity = event.getEntity();
        if (!(entity instanceof Player player)) {
            event.setCancelled(true); // Only players can pick up energy items
            return;
        }

        final Clan clan = this.clanManager.getClanByPlayer(player).orElse(null);
        if (clan == null) {
            return; // Let them pick up the item, but don't give them energy, they can cash it in later
        }

        final Client client = this.clientManager.search().online(player);
        final int energy = energyOpt.getAsInt();

        // Success
        event.getItem().remove();
        event.setCancelled(true);
        clan.grantEnergy(player, energy, "Pickup");
        client.getStatContainer().incrementStat(ClientStat.CLANS_ENERGY_COLLECTED, energy);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIncrementEnergy(LootAwardedEvent event) {
        if (!(event.getContext().getSession().getAudience() instanceof Player player)) {
            return; // Not a player
        }

        if (event.getLoot() instanceof ClanEnergyLoot<?> loot) {
            final StatContainer container = clientManager.search().online(player).getStatContainer();
            container.incrementStat(ClientStat.CLANS_ENERGY_DROPPED, loot.getReward());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnergy(ClanGainEnergyEvent event) {
        final Player player = event.getPlayer();
        if (player == null) return;
        final Gamer gamer = this.clientManager.search().online(player).getGamer();
        final int energy = event.getEnergy();
        // Cues
        new SoundEffect(Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.4f, 2f).play(player);
        final TextComponent text = Component.text("+" + energy + " Clan Energy", TextColor.color(173, 123, 212));
        final BossBarData bossBarData = new BossBarData(text, 1f);
        gamer.getBossBarQueue().add(250,
                BossBarColor.TRANSPARENT,
                new TimedDisplayObject<>(2, true, gmr -> bossBarData));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakEnergyOutsideOfFields(BlockBreakEvent event) {
        if (event.getPlayer().getGameMode().equals(GameMode.CREATIVE)) {
            return;
        }

        if (event.getBlock().getType().name().contains("AMETHYST_BUD") || event.getBlock().getType() == Material.AMETHYST_CLUSTER) {

            if (!clanManager.isFields(event.getPlayer().getLocation())) {
                event.setDropItems(false);

                final int range = maxEnergy - minEnergy;
                // depending on the type, distribute the energy amount between the range of min and max energy
                int amount = switch (event.getBlock().getType()) {
                    case Material.SMALL_AMETHYST_BUD -> minEnergy + UtilMath.RANDOM.nextInt(range / 4);
                    case Material.MEDIUM_AMETHYST_BUD -> minEnergy + UtilMath.RANDOM.nextInt(range / 3);
                    case Material.LARGE_AMETHYST_BUD -> minEnergy + range / 3 + UtilMath.RANDOM.nextInt(range / 3);
                    case Material.AMETHYST_CLUSTER -> minEnergy + 2 * range / 3 + UtilMath.RANDOM.nextInt(range / 3);
                    default -> 0;
                };

                final ItemStack item = ItemView.builder()
                        .material(Material.AMETHYST_SHARD)
                        .displayName(Component.text("Energy Shard", TextColor.color(227, 156, 255)))
                        .lore(Component.text("Deposit this item into your clan core", NamedTextColor.GRAY))
                        .lore(Component.text("to gain energy.", NamedTextColor.GRAY))
                        .lore(Component.empty())
                        .lore(Component.text("This item yields ", NamedTextColor.GRAY)
                                .append(Component.text(amount + " energy", NamedTextColor.YELLOW)))
                        .build()
                        .get();

                item.editMeta(meta -> {
                    final PersistentDataContainer pdc = meta.getPersistentDataContainer();
                    pdc.set(ClansNamespacedKeys.ENERGY_AMOUNT, PersistentDataType.INTEGER, amount);
                    pdc.set(ClansNamespacedKeys.AUTO_DEPOSIT, PersistentDataType.BOOLEAN, true);
                });

                event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), item);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakBlock(BlockBreakEvent event) {
        if (event.getPlayer().getGameMode().equals(GameMode.CREATIVE)) {
            return;
        }

        if(!blockTagManager.isPlayerPlaced(event.getBlock())){
            if (UtilMath.RANDOM.nextDouble() > 0.8) {
                ItemStack energyItem = EnergyItem.SHARD.generateItem(2, true);
                event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), energyItem);
            }
        }
    }

}

