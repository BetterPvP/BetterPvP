package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.clans.core.menu.CoreMenu;
import me.mykindos.betterpvp.clans.clans.events.ChunkClaimEvent;
import me.mykindos.betterpvp.clans.clans.events.ChunkUnclaimEvent;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.store.events.PlayerMountEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.Zones;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;
import java.util.Optional;

@CustomLog
@Singleton
public class ClansWorldListener extends ClanListener {

    private final TypedConfig<ClaimRulesConfig> claimRulesConfig;

    private final Clans clans;
    private final EffectManager effectManager;
    private final EnergyService energyService;
    private final CooldownManager cooldownManager;
    private final WorldBlockHandler worldBlockHandler;
    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;
    private final BlockTagManager blockTagHandler;
    private final ZoneManager zoneManager;
    public static final String AGGRESSIVE_RODDER_UNLOCKED = "aggressive_rodder_unlocked";

    @Inject
    ClansWorldListener(final ClanManager clanManager, final ClientManager clientManager, final Clans clans,
                       final EffectManager effectManager, final EnergyService energyService, final CooldownManager cooldownManager,
                       final WorldBlockHandler worldBlockHandler, ItemRegistry itemRegistry, ItemFactory itemFactory, BlockTagManager blockTagHandler,
                       ZoneManager zoneManager,
                       TypedConfig<ClaimRulesConfig> claimRulesConfig) {
        super(clanManager, clientManager);
        this.clans = clans;
        this.effectManager = effectManager;
        this.energyService = energyService;
        this.cooldownManager = cooldownManager;
        this.worldBlockHandler = worldBlockHandler;
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
        this.blockTagHandler = blockTagHandler;
        this.zoneManager = zoneManager;
        this.claimRulesConfig = claimRulesConfig;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickupArmour(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player) {
            ItemStack itemStack = event.getItem().getItemStack();
            ItemMeta meta = itemStack.getItemMeta();
            if (meta instanceof ArmorMeta armorMeta) {
                ArmorTrim trim = armorMeta.getTrim();
                if (trim != null) {

                    final String material = String.valueOf(trim.getMaterial());

                    if (material.contains("holder=Direct")) {
                        armorMeta.setTrim(new ArmorTrim(TrimMaterial.LAPIS, TrimPattern.DUNE));
                        log.warn("Modified armor trim for player: " + event.getEntity().getName()).submit();
                    }

                    itemStack.setItemMeta(armorMeta);
                }
            }

        }
    }

    @EventHandler
    public void onLogin(final PlayerJoinEvent event) {
        final Optional<Clan> clanOptional = this.clanManager.getClanByPlayer(event.getPlayer());
        clanOptional.ifPresent(clan -> clan.setOnline(true));
    }

    @EventHandler
    public void onLogout(final PlayerQuitEvent event) {
        final Optional<Clan> clanOptional = this.clanManager.getClanByPlayer(event.getPlayer());

        UtilServer.runTaskLater(this.clans, () -> {
            clanOptional.ifPresent(clan -> {
                for (final ClanMember member : clan.getMembers()) {
                    final Player player = Bukkit.getPlayer(member.getUuid());
                    if (player != null) {
                        return;
                    }
                }

                clan.setOnline(false);
            });
        }, 5L);

    }

    @UpdateEvent(delay = 1000)
    public void giveNoFallToPlayersInSpawn() {
        for (final Player player : Bukkit.getOnlinePlayers()) {
            if (player.getLocation().getY() < 150) {
                continue;
            }
            if (this.zoneManager.hasTagAt(player.getLocation(), Zones.SAFE)) {
                this.effectManager.addEffect(player, EffectTypes.NO_FALL, 7000);
            }
        }
    }

    @EventHandler
    public void onInteractBed(final PlayerInteractEvent event) {
        if (!EquipmentSlot.HAND.equals(event.getHand()) || !Action.RIGHT_CLICK_BLOCK.equals(event.getAction())) {
            return;
        }

        final Block block = Objects.requireNonNull(event.getClickedBlock());
        final Optional<Clan> clanOpt = this.clanManager.getClanByChunk(block.getChunk());
        if (clanOpt.isEmpty() || !ClanCore.isCore(block)) {
            return;
        }

        event.setUseInteractedBlock(Event.Result.DENY);
        final Clan clan = clanOpt.get();
        if (clan.getMemberByUUID(event.getPlayer().getUniqueId()).isEmpty()) {
            UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.world.core-use-denied");
            return;
        }

        new CoreMenu(clan, event.getPlayer(), itemFactory).show(event.getPlayer());
    }

    /*
     * Stops players from breaking Item Frames in admin territory
     */
    @EventHandler
    public void onBreak(final HangingBreakByEntityEvent event) {
        if (!this.zoneManager.hasTagAt(event.getEntity().getLocation(), Zones.NO_BUILD)) {
            return;
        }
        if (event.getRemover() instanceof final Player player) {
            final Client client = this.clientManager.search().online(player);
            if (!client.isAdministrating()) {
                event.setCancelled(true);
            }
        }
    }

    /*
     * Another method of stopping players from taking items or breaking Armour Stands
     */
    @EventHandler
    public void armorStand(final PlayerArmorStandManipulateEvent event) {
        final Client client = this.clientManager.search().online(event.getPlayer());
        if (!client.isAdministrating()) {
            event.setCancelled(true);
        }
    }

    /*
     * Stops Armour stands from being broken in admin territory
     */
    @EventHandler
    public void onArmorStandDeath(final EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof ArmorStand || event.getEntity() instanceof ItemFrame) {
            if (!this.zoneManager.hasTagAt(event.getEntity().getLocation(), Zones.NO_BUILD)) {
                return;
            }
            if (event.getDamager() instanceof final Player player) {
                final Client client = this.clientManager.search().online(player);
                if (!client.isAdministrating()) {
                    event.setCancelled(true);
                }
            }
        }
    }

    /*
     * Stops players from interacting with item frames and armour stands (left click)
     */
    @EventHandler
    public void onInteract(final PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.OFF_HAND) {
            return;
        }
        if (event.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        if (event.getClickedBlock() == null) {
            return;
        }

        final Material material = event.getClickedBlock().getType();
        if (material == Material.ITEM_FRAME || material == Material.ARMOR_STAND) {
            if (!this.zoneManager.hasTagAt(event.getClickedBlock().getLocation(), Zones.NO_BUILD)) {
                return;
            }
            final Client client = this.clientManager.search().online(event.getPlayer());
            if (!client.isAdministrating()) {
                event.setCancelled(true);
            }
        }
    }

    /*
     * Stops players from taking stuff off armour stands and item frames in
     * admin territory
     */
    @EventHandler
    public void onInteract(final PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof ArmorStand || event.getRightClicked() instanceof ItemFrame) {
            if (this.zoneManager.hasTagAt(event.getRightClicked().getLocation(), Zones.NO_BUILD)) {
                final Client client = this.clientManager.search().online(event.getPlayer());
                if (!client.isAdministrating()) {
                    event.setCancelled(true);
                }
            }
        }
    }

    /*
     * Logs the location and player of chests that are opened in the wilderness
     * Useful for catching xrayers.
     */
    @EventHandler
    public void onOpenChestInWilderness(final PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.OFF_HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.getClickedBlock() == null) {
            return;
        }

        final Material m = event.getClickedBlock().getType();
        if (m == Material.CHEST || m == Material.TRAPPED_CHEST
                || m == Material.FURNACE || m == Material.DROPPER || m == Material.CAULDRON
                || m == Material.SHULKER_BOX || m == Material.BARREL) {

            final Optional<Clan> clanOptional = this.clanManager.getClanByLocation(event.getPlayer().getLocation());
            if (clanOptional.isPresent()) {
                return;
            }

            final int x = (int) event.getClickedBlock().getLocation().getX();
            final int y = (int) event.getClickedBlock().getLocation().getY();
            final int z = (int) event.getClickedBlock().getLocation().getZ();
            log.info("{} opened a chest at {}, {}, {}, {}", event.getPlayer().getName(), event.getPlayer().getWorld().getName(), x, y, z).submit();
        }

    }

    /**
     * Stop players shooting bows in safezones if they have not taken damage recently
     *
     * @param event The event
     */
    @EventHandler
    public void onShootBow(final EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof final Player player)) {
            return;
        }

        if (this.zoneManager.hasTagAt(player.getLocation(), Zones.SAFE)) {
            final Gamer gamer = this.clientManager.search().online(player).getGamer();
            if (!gamer.isInCombat()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChunkClaim(final ChunkClaimEvent event) {
        event.getChunk().getPersistentDataContainer().set(ClansNamespacedKeys.CLAN,
                PersistentDataType.LONG,
                event.getClan().getId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChunkUnclaim(final ChunkUnclaimEvent event) {
        event.getChunk().getPersistentDataContainer().remove(ClansNamespacedKeys.CLAN);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onJoin(final PlayerJoinEvent event) {
        this.clanManager.expensiveGetClanByPlayer(event.getPlayer()).ifPresentOrElse(clan -> {
            event.getPlayer().setMetadata("clan", new FixedMetadataValue(this.clans, clan.getId()));
            clan.getMember(event.getPlayer().getUniqueId()).setClientName(event.getPlayer().getName());
        }, () -> {
            event.getPlayer().removeMetadata("clan", this.clans);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(final PlayerQuitEvent event) {
        event.getPlayer().removeMetadata("clan", this.clans);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFishMechanics(final PlayerFishEvent event) {

        if (event.getCaught() instanceof final Player player) {
            final boolean aggressiveRodderUnlocked = hasAggressiveRodderUnlocked(event.getPlayer());
            if (aggressiveRodderUnlocked) {
                event.getPlayer().removeMetadata(AGGRESSIVE_RODDER_UNLOCKED, this.clans);
            }

            if (!this.energyService.use(event.getPlayer(), "Fishing Rod", 15.0, true)) {
                event.setCancelled(true);
                return;
            }

            event.setCancelled(true);
            event.getHook().remove();

            if (player.equals(event.getPlayer())) {
                return;
            }

            Optional<Clan> playerClanoptional = this.clanManager.getClanByPlayer(event.getPlayer());
            if (playerClanoptional.isEmpty()) {
                return;
            }

            Optional<Clan> targetClanOptional = this.clanManager.getClanByPlayer(player);
            if (targetClanOptional.isEmpty()) {
                return;
            }

            Clan targetClan = targetClanOptional.get();
            Clan playerClan = playerClanoptional.get();

            final boolean friendly = targetClan.equals(playerClan) || targetClan.isAllied(playerClan);
            if (!friendly && !aggressiveRodderUnlocked) {
                return;
            }

            if (effectManager.hasEffect(player, EffectTypes.PROTECTION)) {
                return;
            }

            if (this.clanManager.isInSafeZone(player)) {
                return;
            }

            if (player.getLocation().distance(event.getPlayer().getLocation()) < 2) {
                return;
            }

            final var trajectory = UtilVelocity.getTrajectory(player, event.getPlayer()).normalize();
            player.setVelocity(trajectory.multiply(2).setY(Math.min(20, trajectory.getY())));

        }
    }

    private boolean hasAggressiveRodderUnlocked(final Player player) {
        return player.hasMetadata(AGGRESSIVE_RODDER_UNLOCKED);
    }

    @EventHandler
    public void onFishingHookHit(final ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof FishHook)) {
            return;
        }

        if (event.getHitEntity() instanceof Item) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAnvilUse(PrepareAnvilEvent event) {
        event.getView().setRepairCost(9001);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMinecartCollide(VehicleEntityCollisionEvent event) {
        if (!(event.getVehicle() instanceof Minecart)) return;
        if (!(event.getEntity() instanceof Player player)) return;
        Optional<Clan> playerClanOptional = clanManager.getClanByPlayer(player);
        if (playerClanOptional.isEmpty()) {
            event.setCancelled(true);
            return;
        }

        Optional<Clan> locationClanOptional = clanManager.getClanByLocation(event.getVehicle().getLocation());
        if (locationClanOptional.isEmpty()) {
            event.setCancelled(true);
            return;
        }

        if (playerClanOptional.get().equals(locationClanOptional.get())) return;

        event.setCancelled(true);

    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityInteract(EntityInteractEvent event) {
        if (event.getEntity() instanceof Player) return;

        if (BlockKinds.isPressurePlate(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlayerStepOnPlate(PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL) return;

        final Block clickedBlock = event.getClickedBlock();
        if (clickedBlock == null) return;
        if (!BlockKinds.isPressurePlate(clickedBlock)) return;
        final Optional<Clan> clanOptional = clanManager.getClanByLocation(clickedBlock.getLocation());

        if (clanOptional.isEmpty()) return;

        final Clan clan = clanOptional.get();

        if (clan.isOnline()) return;

        event.setCancelled(true);
    }

    @EventHandler
    public void onThrowSnowballOrEgg(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick()) return;
        if (event.getHand() != EquipmentSlot.HAND) return;

        ItemStack itemInMainHand = event.getPlayer().getInventory().getItemInMainHand();
        if (itemInMainHand.getType() == Material.SNOWBALL || itemInMainHand.getType() == Material.EGG) {
            event.setUseItemInHand(Event.Result.DENY);
            event.setUseInteractedBlock(Event.Result.DENY);
            event.getPlayer().getInventory().remove(itemInMainHand);
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onMount(PlayerMountEvent playerMountEvent) {
        if (playerMountEvent.isCancelled()) return;

        Optional<Clan> playerClanOptional = clanManager.getClanByPlayer(playerMountEvent.getPlayer());
        Optional<Clan> playerLocationClanOptional = clanManager.getClanByLocation(playerMountEvent.getPlayer().getLocation());

        if (playerLocationClanOptional.isEmpty()) {
            return;
        }

        Clan playerLocationClan = playerLocationClanOptional.get();

        ClanRelation relation = clanManager.getRelation(playerLocationClan, playerClanOptional.orElse(null));
        if (relation != ClanRelation.SELF && relation != ClanRelation.ALLY) {
            playerMountEvent.cancel("clans.world.mount-territory-denied");
        }
    }

}
