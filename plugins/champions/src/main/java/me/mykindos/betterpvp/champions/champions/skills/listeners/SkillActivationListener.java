package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggleSkill;
import me.mykindos.betterpvp.champions.effects.ChampionsEffectTypes;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.click.events.RightClickEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseInteractSkillEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseToggleSkillEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;

/** Turns clicks and drops with a skill weapon into skill uses, and holds back clicks that should not use one. */
@Singleton
public class SkillActivationListener implements Listener {

    private final BuildManager buildManager;
    private final RoleManager roleManager;
    private final CooldownManager cooldownManager;
    private final EffectManager effectManager;
    private final ClientManager clientManager;
    private final ItemFactory itemFactory;

    private final HashSet<UUID> inventoryDrop = new HashSet<>();

    @Inject
    SkillActivationListener(BuildManager buildManager, RoleManager roleManager, CooldownManager cooldownManager,
                            EffectManager effectManager, ClientManager clientManager, ItemFactory itemFactory) {
        this.buildManager = buildManager;
        this.roleManager = roleManager;
        this.cooldownManager = cooldownManager;
        this.effectManager = effectManager;
        this.clientManager = clientManager;
        this.itemFactory = itemFactory;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrop(InventoryClickEvent event) {
        if (event.getAction().name().contains("DROP")) {
            if (event.getWhoClicked() instanceof Player player) {
                inventoryDrop.add(player.getUniqueId());
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        inventoryDrop.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (inventoryDrop.contains(player.getUniqueId())) {
            inventoryDrop.remove(player.getUniqueId());
            return;
        }
        ItemStack droppedItem = event.getItemDrop().getItemStack();

        final SkillType type = SkillWeapons.getTypeFrom(droppedItem);
        if (type != SkillType.SWORD && type != SkillType.AXE) {
            final Optional<ItemInstance> itemOpt = itemFactory.fromItemStack(droppedItem);
            if (itemOpt.isEmpty()) {
                return; // Not a valid item
            }

            ItemInstance itemInstance = itemOpt.get();
            if (!(itemInstance.getBaseItem() instanceof WeaponItem)) {
                return;
            }
        }

        Role role = roleManager.getRole(player).orElse(null);
        if (role == null) return;

        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            GamerBuilds builds = gamerBuildsOptional.get();

            RoleBuild build = builds.getActiveBuild(role);
            if (build == null) return;

                for (BuildSkill buildSkill : build.getActiveSkills()) {
                    // Skip if not a toggle skill
                    if (!(buildSkill.getSkill() instanceof ToggleSkill)) continue;

                    // Check if they have booster
                    int level = getLevel(player, buildSkill);

                    UtilServer.callEvent(new PlayerUseToggleSkillEvent(player, buildSkill.getSkill(), level));
                    event.setCancelled(true);
                }
            }
        }

    // Show shield for channel skills
    @EventHandler
    public void onRightClick(RightClickEvent event) {
        Player player = event.getPlayer();
        ItemStack mainHand = player.getInventory().getItemInMainHand();

        SkillType skillType = SkillWeapons.getTypeFrom(mainHand);
        if (skillType == null) {
            return;
        }

        Role role = roleManager.getRole(player).orElse(null);
        if (role == null) return;

        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            GamerBuilds builds = gamerBuildsOptional.get();

            RoleBuild build = builds.getActiveBuild(role);
            if (build == null) return;

            Optional<Skill> skillOptional = build.getActiveSkills().stream()
                    .map(BuildSkill::getSkill)
                    .filter(skill -> skill instanceof InteractSkill && skill.getType() == skillType).findFirst();

            if (skillOptional.isPresent()) {
                Skill skill = skillOptional.get();

                if (skill instanceof ChannelSkill channelSkill) {
                    if (channelSkill.shouldShowShield(player)) {
                        event.setBlockingItem(channelSkill.isShieldInvisible() ? RightClickEvent.INVISIBLE_BLOCKING_ITEM : ItemStack.of(Material.SHIELD));
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onRightClickCancellations(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick()) return;

        Player player = event.getPlayer();

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block block = event.getClickedBlock();
            if (block != null) {
                if (block.getType().name().contains("SPONGE")) {
                    // Only cancel if the sponge is below the player
                    if (block.getLocation().getY() < player.getLocation().getY()) {
                        event.setUseItemInHand(Event.Result.DENY);
                        return;
                    }
                } else if (block.getType().name().contains("DOOR")) {
                    cooldownManager.use(event.getPlayer(), "DoorAccess", 0.01, false);
                    event.setUseItemInHand(Event.Result.DENY);
                    return;
                }
            }
        }

    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSkillActivate(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL) return;
        if (event.getHand() == EquipmentSlot.OFF_HAND) return;
        if (event.useItemInHand() == Event.Result.DENY) return;
        if (BlockKinds.usable(event.getClickedBlock())) return;
        if (cooldownManager.hasCooldown(event.getPlayer(), "DoorAccess")) return;


        final Player player = event.getPlayer();
        final Client client = clientManager.search().online(player);
        final Gamer gamer = client.getGamer();

        final ItemStack mainHand = player.getInventory().getItemInMainHand();
        final Block clickedBlock = event.getClickedBlock();

        if (clickedBlock != null) {
            if (UtilItem.isAxe(mainHand) && BlockKinds.isLog(clickedBlock.getType())) {
                if (gamer.isInCombat()) {
                    event.setUseInteractedBlock(Event.Result.DENY);
                    event.setUseItemInHand(Event.Result.DENY);
                } else {
                    return;
                }
            }
        }

        SkillType skillType = SkillWeapons.getTypeFrom(mainHand);
        if (skillType == null) {
            return;
        }

        if (skillType != SkillType.BOW && (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK)) {
            return;
        }

        Role role = roleManager.getRole(player).orElse(null);
        if (role == null) return;

        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            GamerBuilds builds = gamerBuildsOptional.get();

            RoleBuild build = builds.getActiveBuild(role);
            if (build == null) return;

                Optional<Skill> skillOptional = build.getActiveSkills().stream()
                        .map(BuildSkill::getSkill)
                        .filter(skill -> skill instanceof InteractSkill && skill.getType() == skillType).findFirst();

            if (skillOptional.isPresent()) {
                Skill skill = skillOptional.get();

                if (skill.isInteractionDriven()) {
                    return; // Spike (CLANS-225): SkillInteractionListener routes this skill
                }

                if (skill instanceof InteractSkill interactSkill) {
                    if (!Arrays.asList(interactSkill.getActions()).contains(event.getAction())) {
                        return;
                    }
                }

                int level = getLevel(player, build.getBuildSkill(skillType));
                UtilServer.callEvent(new PlayerUseInteractSkillEvent(player, skill, level));

            }

        }
    }

    private int getLevel(Player player, BuildSkill buildSkill) {
        int level = buildSkill.getLevel();
        if (level == 0) return 0;

        SkillType skillType = buildSkill.getSkill().getType();
        if ((skillType == SkillType.AXE || skillType == SkillType.SWORD || skillType == SkillType.BOW)
                && SkillWeapons.hasBooster(player)) {
            level++;
        }

        EffectType effectType = ChampionsEffectTypes.getBoostEffectForSkill(skillType);
        if (effectType != null) {
            Optional<Effect> effectOptional = effectManager.getEffect(player, effectType);
            if (effectOptional.isPresent()) {
                level += effectOptional.get().getAmplifier();
            }
        }

        return level;
    }
}
