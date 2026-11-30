package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.clans.clans.insurance.InsuranceType;
import me.mykindos.betterpvp.clans.clans.zone.ClanZones;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.blockbreak.event.ScriptedBlockPlaceEvent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.world.zone.ZoneInteractEvent;
import me.mykindos.betterpvp.core.world.zone.ZoneInteraction;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.Zones;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;

import java.util.Optional;

/**
 * Who may build, break and use things in clan territory, and the pistons, explosions and blocks that would get around it.
 */
@Singleton
public class TerritoryProtectionListener extends ClanListener {

    private final TypedConfig<ClaimRulesConfig> claimRulesConfig;
    private final CooldownManager cooldownManager;
    private final ZoneManager zoneManager;
    private final Clans clans;
    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;

    @Inject
    TerritoryProtectionListener(ClanManager clanManager, ClientManager clientManager,
                                TypedConfig<ClaimRulesConfig> claimRulesConfig, CooldownManager cooldownManager,
                                ZoneManager zoneManager, Clans clans, ItemRegistry itemRegistry,
                                ItemFactory itemFactory) {
        super(clanManager, clientManager);
        this.claimRulesConfig = claimRulesConfig;
        this.cooldownManager = cooldownManager;
        this.zoneManager = zoneManager;
        this.clans = clans;
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
    }

    /**
     * Access gate for {@link ScriptedBlockPlaceEvent}. Runs at NORMAL — earlier listeners
     * (e.g. {@code FieldsListener} at LOW) get a chance to set
     * {@link Event.Result#ALLOW} and bypass the check. If nobody has claimed the placement
     * (result still {@link Event.Result#DEFAULT}) and the location is in another clan's
     * territory, we silently cancel via a {@code zoneManager.queryAccess} probe with
     * {@code inform=false} — no chat spam for ability-driven placements.
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onScriptedBlockPlace(final ScriptedBlockPlaceEvent event) {
        if (event.isCancelled()) return;
        if (event.getResult() != Event.Result.DEFAULT) return;

        final Player player = event.getPlayer();
        final Block block = event.getBlock();

        if (block.getWorld().getName().equals("tutorial")) return;

        if (clanManager.getClanByLocation(block.getLocation()).isEmpty()) return; // unclaimed — allow

        if (zoneManager.queryAccess(player, block.getLocation(), ZoneInteraction.PLACE, block, false) == Event.Result.DENY) {
            event.setCancelled(true);
        }
    }

    /**
     * Territory protection consumes the centralized {@link ZoneInteractEvent} (fired by the core
     * {@code ZoneInteractionListener}) rather than hooking the Bukkit block events directly.
     * <p>
     * This handler is the <b>decision</b>: it runs the relation/rank/pillage logic and sets the verdict to
     * {@code DENY} when the action is disallowed — the core listener applies the cancellation. It runs at {@code LOW}
     * so later consumers (e.g. the Fields ore system at {@code HIGHEST}) see the verdict and can react. The denial
     * <b>message</b> is emitted separately at {@code MONITOR} ({@link #onTerritoryDenyMessage}) so consumers that
     * suppress it (Fields, mining detonation) are honoured.
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onTerritoryZoneInteract(final ZoneInteractEvent event) {
        if (!event.getZone().hasTag(ClanZones.TERRITORY)) {
            return;
        }

        final Block block = event.getBlock();
        if (block == null) {
            return;
        }

        final Player player = event.getPlayer();
        final Client client = this.clientManager.search().online(player);
        if (client.isAdministrating()) {
            return;
        }

        if (block.getWorld().getName().equals("tutorial")) {
            return;
        }

        final Clan clan = this.clanManager.getClanByPlayer(player).orElse(null);
        final Clan locationClan = this.clanManager.getClanByLocation(block.getLocation()).orElse(null);
        if (locationClan == null) {
            return;
        }

        switch (event.getInteraction()) {
            case BREAK -> handleTerritoryBreak(event, player, clan, locationClan, block);
            case PLACE -> handleTerritoryPlace(event, player, clan, locationClan, block);
            case INTERACT -> handleTerritoryInteract(event, player, clan, locationClan, block);
            default -> {
            }
        }
    }

    private void handleTerritoryBreak(ZoneInteractEvent event, Player player, Clan clan, Clan locationClan, Block block) {
        if (!locationClan.equals(clan)) {
            if (this.clanManager.getPillageHandler().isPillaging(clan, locationClan) && locationClan.getCore().isDead()) {
                if (block.getState() instanceof Container
                        && !this.cooldownManager.use(player, "Break Container", claimRulesConfig.get().getContainerBreakCooldown(), true)) {
                    event.setResult(Event.Result.DENY);
                    return;
                }

                this.clanManager.addInsurance(locationClan, block, InsuranceType.BREAK);
                return;
            }

            event.setResult(Event.Result.DENY);
        } else {
            if (!clan.getMember(player.getUniqueId()).hasRank(ClanMember.MemberRank.MEMBER)) {
                event.setResult(Event.Result.DENY);
            }
        }
    }

    private void handleTerritoryPlace(ZoneInteractEvent event, Player player, Clan clan, Clan locationClan, Block block) {
        if (block.getType().hasGravity() && !claimRulesConfig.get().isAllowGravityBlocks()) {
            event.setResult(Event.Result.DENY);
            return;
        }

        if (!locationClan.equals(clan)) {
            if (this.clanManager.getPillageHandler().isPillaging(clan, locationClan) && locationClan.getCore().isDead()) {
                this.clanManager.addInsurance(locationClan, block, InsuranceType.PLACE);
                return;
            }

            event.setResult(Event.Result.DENY);
        } else {
            if (!clan.getMember(player.getUniqueId()).hasRank(ClanMember.MemberRank.MEMBER)) {
                event.setResult(Event.Result.DENY);
            }
        }
    }

    private void handleTerritoryInteract(ZoneInteractEvent event, Player player, Clan clan, Clan locationClan, Block block) {
        final Material material = block.getType();

        if (locationClan != clan) {
            if (material == Material.REDSTONE_ORE || material == Material.DEEPSLATE_REDSTONE_ORE) {
                return;
            }

            final ClanRelation relation = this.clanManager.getRelation(clan, locationClan);
            if (relation == ClanRelation.ALLY_TRUST && block.getBlockData() instanceof Openable && material != Material.BARREL && locationClan.isOnline()) {
                return;
            }

            if (this.clanManager.getPillageHandler().isPillaging(clan, locationClan) && locationClan.getCore().isDead()) {
                return;
            }

            if (BlockKinds.usable(block)) {
                event.setResult(Event.Result.DENY);
            }
        } else {
            if (!clan.getMember(player.getUniqueId()).hasRank(ClanMember.MemberRank.MEMBER) && block.getState() instanceof Container) {
                event.setResult(Event.Result.DENY);
            }
        }
    }

    /**
     * Emits the territory denial message at {@code MONITOR}, after all consumers have finalized the verdict and the
     * {@code inform} flag — so a consumer that handled the interaction another way (Fields ore mining, mining
     * detonation) can suppress the message by clearing {@code inform}.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onTerritoryDenyMessage(final ZoneInteractEvent event) {
        if (event.getResult() != Event.Result.DENY || !event.isInform()) {
            return;
        }
        if (!event.getZone().hasTag(ClanZones.TERRITORY)) {
            return;
        }

        final Block block = event.getBlock();
        if (block == null) {
            return;
        }

        final Player player = event.getPlayer();
        final Clan clan = this.clanManager.getClanByPlayer(player).orElse(null);
        final Clan locationClan = this.clanManager.getClanByLocation(block.getLocation()).orElse(null);
        if (locationClan == null) {
            return;
        }

        final String blockName = UtilFormat.cleanString(block.getType().name());
        if (!locationClan.equals(clan)) {
            final ClanRelation relation = this.clanManager.getRelation(clan, locationClan);
            final Component owner = Component.text("Clan " + locationClan.getName(), relation.getPrimary());
            switch (event.getInteraction()) {
                case BREAK -> UtilMessage.message(player, "clans.prefix", "clans.world.break.denied",
                        Component.text(blockName, NamedTextColor.GREEN), owner);
                case PLACE -> UtilMessage.message(player, "clans.prefix", "clans.world.place.denied",
                        Component.text(blockName, NamedTextColor.GREEN), owner);
                case INTERACT -> UtilMessage.message(player, "clans.prefix", "clans.world.use.denied",
                        Component.text(blockName, NamedTextColor.GREEN), owner);
                default -> {
                }
            }
        } else {
            switch (event.getInteraction()) {
                case BREAK -> UtilMessage.message(player, "clans.prefix", "clans.world.recruit-break-denied");
                case PLACE -> UtilMessage.message(player, "clans.prefix", "clans.world.recruit-place-denied");
                case INTERACT -> UtilMessage.message(player, "clans.prefix", "clans.world.recruit-access-denied",
                        Component.text(blockName, NamedTextColor.GREEN));
                default -> {
                }
            }
        }
    }

    /*
     * Stops players from breaking other clans bases with pistons on the outside
     */
    @EventHandler
    public void onPlacePistonWilderness(final BlockPlaceEvent event) {
        if (event.isCancelled()) {
            return;
        }
        if (!event.getBlock().getType().name().contains("PISTON")) {
            return;
        }

        if (this.clanManager.getClanByLocation(event.getBlock().getLocation()).isEmpty()) {
            final Client client = this.clientManager.search().online(event.getPlayer());
            if (client.isAdministrating()) {
                return;
            }

            event.setCancelled(true);
            UtilMessage.message(event.getPlayer(), "core.prefix.restriction", "clans.world.piston-wilderness-denied");
        }
    }

    /*
     * Stops players from breaking other clans bases with pistons on the outside
     */
    @EventHandler
    public void onPistonEvent(final BlockPistonRetractEvent event) {
        final Optional<Clan> locationClanOptional = this.clanManager.getClanByLocation(event.getBlock().getLocation());

        for (final Block block : event.getBlocks()) {
            final Optional<Clan> blockClanOptional = this.clanManager.getClanByLocation(block.getLocation());
            blockClanOptional.ifPresent(blockClan -> {
                if (!blockClanOptional.equals(locationClanOptional)) {
                    event.setCancelled(true);
                }
            });
        }
    }

    /*
     * Turns lapis into water when placed.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLapisPlace(final BlockPlaceEvent event) {
        BaseItem waterBlock = itemRegistry.getItem(new NamespacedKey(clans, "water_block"));
        final Optional<ItemInstance> itemOpt = itemFactory.fromItemStack(event.getItemInHand());
        if (event.getBlock().getType() != Material.LAPIS_BLOCK || itemOpt.isEmpty() || !itemOpt.get().getBaseItem().equals(waterBlock)) {
            return;
        }

        final Client client = this.clientManager.search().online(event.getPlayer());
        if (client.isAdministrating()) {
            return;
        }

        final Optional<Clan> locationClanOptional = this.clanManager.getClanByLocation(event.getBlock().getLocation());
        final Optional<Clan> playerClanOptional = this.clanManager.getClanByPlayer(event.getPlayer());

        if (locationClanOptional.isEmpty() || playerClanOptional.isEmpty() || !locationClanOptional.equals(playerClanOptional)) {
            if (event.getBlock().getLocation().getY() > 32) {
                UtilMessage.message(event.getPlayer(), "core.prefix.clans", "clans.world.water-own-territory-only");
                event.setCancelled(true);
                return;
            }
        }

        final Block block = event.getBlock();
        block.setType(Material.WATER);
        block.getLocation().getWorld().playSound(block.getLocation(), Sound.ENTITY_GENERIC_SPLASH, 1.0F, 1.0F);
        block.getState().update();

    }

    /*
     * Prevent obsidian from being broken by non admins
     */
    @EventHandler
    public void onBreakObsidian(final BlockBreakEvent event) {

        if (event.getBlock().getType() == Material.OBSIDIAN) {
            final Player player = event.getPlayer();
            event.setCancelled(true);
            if (this.zoneManager.hasTagAt(event.getBlock().getLocation(), Zones.NO_BUILD)) {
                UtilMessage.message(player, "core.prefix.server", "clans.world.obsidian-break-denied");
                return;
            }

            event.getBlock().setType(Material.AIR);
            UtilMessage.message(player, "core.prefix.server", "clans.world.obsidian-break-denied");
        }
    }

    @EventHandler
    public void onCoreExplode(BlockExplodeEvent event) {
        if (event.getBlock().getType() == Material.RESPAWN_ANCHOR) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRedstoneItemPlace(BlockPlaceEvent event) {

        Block block = event.getBlockPlaced();
        BlockData data = block.getBlockData();

        // TODO remove this when players are given persistent leaves again
        // Check if the block is actually a leaf block
        if (data instanceof Leaves leaves) {
            // If persistent is false, the leaf is natural
            leaves.setPersistent(true);
            block.setBlockData(leaves);
        }

        if (BlockKinds.isRedstone(block)) {

            // Don't run the code if the block was placed within a claim
            if (clanManager.getClanByLocation(block.getLocation()).isPresent()) {
                return;
            }

            final int LOWER_BOUND = -1;
            Player player = event.getPlayer();
            Clan playerClan = clanManager.getClanByPlayer(player).orElse(null);

            for (int x = LOWER_BOUND; x <= 1; x++) {
                for (int z = LOWER_BOUND; z <= 1; z++) {
                    Block targetBlock = event.getBlockPlaced().getRelative(x, 0, z);

                    Optional<Clan> targetBlockLocationClanOptional = clanManager.getClanByLocation(targetBlock.getLocation());
                    if (targetBlockLocationClanOptional.isPresent()) {
                        if (playerClan == null || !playerClan.equals(targetBlockLocationClanOptional.get())) {
                            UtilMessage.message(player, "core.prefix.clans", "clans.world.place-edge-of-claim-denied");
                            event.setCancelled(true);
                            return;
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.isCancelled()) return;

        Optional<Clan> clanOptional = clanManager.getClanByLocation(event.getBlock().getLocation());
        if (clanOptional.isEmpty()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.isCancelled()) return;

        Optional<Clan> clanOptional = clanManager.getClanByLocation(event.getBlock().getLocation());
        if (clanOptional.isEmpty()) {
            event.setCancelled(true);
        }
    }
}
