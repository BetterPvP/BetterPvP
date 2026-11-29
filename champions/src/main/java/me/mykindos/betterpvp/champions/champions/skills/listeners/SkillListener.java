package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Data;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.builds.event.ChampionsBuildLoadedEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.ApplyBuildEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillDequipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillEquipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillUpdateEvent;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeEvent;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareArrowSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggleSkill;
import me.mykindos.betterpvp.champions.effects.ChampionsEffectTypes;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.click.events.RightClickEvent;
import me.mykindos.betterpvp.core.combat.events.PlayerCombatFeatureStateChangeEvent;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseInteractSkillEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseToggleSkillEvent;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.utilities.UtilBlock;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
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
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

@Singleton
@BPvPListener
@CustomLog
public class SkillListener implements Listener {

    private final BuildManager buildManager;
    private final RoleManager roleManager;
    private final CooldownManager cooldownManager;
    private final EnergyService energyService;
    private final EffectManager effectManager;
    private final ClientManager clientManager;
    private final ChampionsSkillManager skillManager;
    private final ItemFactory itemFactory;
    private final CombatFeaturesService combatFeaturesService;

    private final HashSet<UUID> inventoryDrop = new HashSet<>();
    private final Map<UUID, DelayedEntry> delayedCooldowns = new WeakHashMap<>();

    @Inject
    SkillListener(BuildManager buildManager, RoleManager roleManager, CooldownManager cooldownManager,
                         EnergyService energyService, EffectManager effectManager, ClientManager clientManager,
                         ChampionsSkillManager skillManager, ItemFactory itemFactory, CombatFeaturesService combatFeaturesService) {
        this.buildManager = buildManager;
        this.roleManager = roleManager;
        this.cooldownManager = cooldownManager;
        this.energyService = energyService;
        this.effectManager = effectManager;
        this.clientManager = clientManager;
        this.skillManager = skillManager;
        this.itemFactory = itemFactory;
        this.combatFeaturesService = combatFeaturesService;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUseSkill(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;

        final @NotNull Player player = event.getPlayer();
        final IChampionsSkill skill = event.getSkill();
        final int level = event.getLevel();

        if (!skill.canUse(player)) {
            event.setCancelled(true);
            return;
        }

        if (skill instanceof EnergySkill energySkill && !(skill instanceof ActiveToggleSkill)) {
            if (energySkill.getEnergy(level) > 0) {
                if (skill instanceof CooldownSkill cooldownSkill) {
                    if (cooldownManager.hasCooldown(player, skill.getName())) {
                        if (cooldownSkill.showCooldownFinished()) {
                            cooldownManager.informCooldown(player, skill.getName());
                        }
                        event.setCancelled(true);
                        return;
                    }
                }
                if (!energyService.use(player, skill.getName(), energySkill.getEnergy(level), true)) {
                    event.setCancelled(true);
                    return;
                }
            }

        }

        if (skill instanceof CooldownSkill cooldownSkill && !(skill instanceof PrepareArrowSkill)) {
            if (cooldownSkill.isDelayedSkill()) {

                // if they already have a cooldown, prevent as usual
                if (cooldownManager.hasCooldown(player, skill.getName())) {
                    if (cooldownSkill.showCooldownFinished()) {
                        cooldownManager.informCooldown(player, skill.getName());
                    }
                    event.setCancelled(true);
                    return;
                }

                // prevent spamming by cancelling if player is already tracked as using a delayed skill
                final @NotNull UUID id = player.getUniqueId();
                if (delayedCooldowns.containsKey(id)) {
                    event.setCancelled(true);
                    return;
                }

                // allow use but track for delayed cooldown processing
                delayedCooldowns.put(id, new DelayedEntry(cooldownSkill, level));
                // do not start cooldown now
            } else {
                if (!cooldownManager.use(player, skill.getName(), cooldownSkill.getCooldown(level),
                        cooldownSkill.showCooldownFinished(), true, cooldownSkill.isCancellable(), cooldownSkill::shouldDisplayActionBar, cooldownSkill.getPriority())) {
                    event.setCancelled(true);
                }
            }
        } else if (skill instanceof PrepareArrowSkill prepareArrowSkill) {
            if (cooldownManager.hasCooldown(player, skill.getName())) {

                if (prepareArrowSkill.showCooldownFinished()) {
                    UtilMessage.message(player, "core.prefix.cooldown", "champions.skill.cooldown",
                            skill.getDisplayName().color(NamedTextColor.GREEN),
                            Component.text(String.valueOf(Math.max(0, cooldownManager.getAbilityRecharge(player, skill.getName()).getRemaining())), NamedTextColor.GREEN));
                }
                event.setCancelled(true);
            }
        }

    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFinishUseSkill(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;

        Player player = event.getPlayer();
        IChampionsSkill skill = event.getSkill();
        int level = event.getLevel();

        if (skill instanceof InteractSkill interactSkill) {
            if (!interactSkill.activate(player, level)) {
                event.setCancelled(true);
            }
        } else if (skill instanceof ToggleSkill toggleSkill) {
            toggleSkill.toggle(player, level);
        }

        if (skill.displayWhenUsed()) {
            sendSkillUsed(player, skill, level);
        }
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

            RoleBuild build = builds.getActiveBuilds().get(role.getName());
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

            RoleBuild build = builds.getActiveBuilds().get(role.getName());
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
        if (UtilBlock.usable(event.getClickedBlock())) return;
        if (cooldownManager.hasCooldown(event.getPlayer(), "DoorAccess")) return;


        final Player player = event.getPlayer();
        final Client client = clientManager.search().online(player);
        final Gamer gamer = client.getGamer();

        final ItemStack mainHand = player.getInventory().getItemInMainHand();
        final Block clickedBlock = event.getClickedBlock();

        if (clickedBlock != null) {
            if (UtilItem.isAxe(mainHand) && UtilBlock.isLog(clickedBlock.getType())) {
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

            RoleBuild build = builds.getActiveBuilds().get(role.getName());
            if (build == null) return;

                Optional<Skill> skillOptional = build.getActiveSkills().stream()
                        .map(BuildSkill::getSkill)
                        .filter(skill -> skill instanceof InteractSkill && skill.getType() == skillType).findFirst();

            if (skillOptional.isPresent()) {
                Skill skill = skillOptional.get();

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

    private void sendSkillUsed(Player player, IChampionsSkill skill, int level) {
        if (skill instanceof PrepareSkill) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.prepared",
                    skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));

        } else {
            if (!(skill instanceof ChannelSkill) && !(skill instanceof ActiveToggleSkill)) {
                UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.used",
                        skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUseSkillDisabled(PlayerUseSkillEvent event) {
        Player player = event.getPlayer();
        IChampionsSkill skill = event.getSkill();

        if (!skill.isEnabled()) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.disabled",
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            event.setCancelled(true);

        }
    }

    @EventHandler
    public void onUseSkillWhileSlowed(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;

        IChampionsSkill skill = event.getSkill();
        Player player = event.getPlayer();

        if (skill.canUseWhileSlowed()) return;

        if (player.hasPotionEffect(PotionEffectType.SLOWNESS)) {
            UtilMessage.message(player, event.getSkill().getClassType().getDisplayName(),
                    "champions.skill.slowed", event.getSkill().getDisplayName().color(NamedTextColor.GREEN));
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onUseSkillWhileLevitating(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;
        IChampionsSkill skill = event.getSkill();
        Player player = event.getPlayer();

        if (skill.canUseWhileLevitating()) return;

        if (player.hasPotionEffect(PotionEffectType.LEVITATION)) {
            UtilMessage.message(player, event.getSkill().getClassType().getDisplayName(),
                    "champions.skill.levitating", event.getSkill().getDisplayName().color(NamedTextColor.GREEN));
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onUseSkillInLiquid(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;

        Player player = event.getPlayer();
        IChampionsSkill skill = event.getSkill();

        if (skill.canUseInLiquid()) return;

        if (UtilBlock.isInLiquid(player)) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.liquid",
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onUseSkillWhileSilenced(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        IChampionsSkill skill = event.getSkill();
        if (skill.ignoreNegativeEffects()) return;
        if (skill.canUseWhileSilenced()) return;
        if (effectManager.hasEffect(player, EffectTypes.SILENCE)) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.silenced",
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            player.playSound(player.getLocation(), Sound.ENTITY_BAT_HURT, 1.0f, 1.0f);
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSkillEquip(SkillEquipEvent event) {
        if (!combatFeaturesService.isActive(event.getPlayer())) {
            return;
        }
        final Gamer gamer = this.clientManager.search().online(event.getPlayer()).getGamer();
        event.getBuildSkill().getSkill().trackPlayer(event.getPlayer(), gamer);
    }

    @EventHandler
    public void onSkillDequip(SkillDequipEvent event) {
        final Gamer gamer = this.clientManager.search().online(event.getPlayer()).getGamer();
        event.getBuildSkill().getSkill().invalidatePlayer(event.getPlayer(), gamer);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoadBuilds(ChampionsBuildLoadedEvent event) {
        final Player player = event.getPlayer();
        if (!combatFeaturesService.isActive(player)) {
            return;
        }

        Role role = roleManager.getRole(player).orElse(null);
        if (role == null) {
            return;
        }

        GamerBuilds builds = event.getGamerBuilds();

        // Track new skills
        String name = role.getName();
        RoleBuild build = builds.getActiveBuilds().get(name);
        if (build != null) {
            final Gamer gamer = this.clientManager.search().online(player).getGamer();
            build.getActiveSkills().forEach(skill -> skill.getSkill().trackPlayer(player, gamer));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onApplyBuild(ApplyBuildEvent event) {
        final Player player = event.getPlayer();
        if (!combatFeaturesService.isActive(player)) {
            return;
        }
        final Gamer gamer = this.clientManager.search().online(player).getGamer();
        event.getOldBuild().getActiveSkills().forEach(skill -> skill.getSkill().invalidatePlayer(player, gamer));
        event.getNewBuild().getActiveSkills().forEach(skill -> skill.getSkill().trackPlayer(player, gamer));
    }

    @EventHandler
    public void onRoleChange(RoleChangeEvent event) {
        if (!(event.getLivingEntity() instanceof Player player)) {
            return;
        }
        if (!combatFeaturesService.isActive(player)) {
            return;
        }
        final Role newRole = event.getRole();
        final Role previousRole = event.getPrevious();

        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            GamerBuilds builds = gamerBuildsOptional.get();
            final Gamer gamer = this.clientManager.search().online(player).getGamer();

            // Invalidate old skills
            String name = previousRole == null ? null : previousRole.getName();
            RoleBuild build = builds.getActiveBuilds().get(name);
            if (build != null) {
                build.getActiveSkills().stream().filter(Objects::nonNull).forEach(skill -> skill.getSkill().invalidatePlayer(player, gamer));
            }

            // Track with new skills
            name = newRole == null ? null : newRole.getName();
            build = builds.getActiveBuilds().get(name);
            if (build != null) {
                build.getActiveSkills().stream().filter(Objects::nonNull).forEach(skill -> skill.getSkill().trackPlayer(player, gamer));
            }
        }
    }

    @EventHandler
    public void onSkillUpdate(SkillUpdateEvent event) {
        final Gamer gamer = this.clientManager.search().online(event.getPlayer()).getGamer();
        event.getBuildSkill().getSkill().updatePlayer(event.getPlayer(), gamer);
    }

    @EventHandler
    public void onCombatFeatureStateChange(PlayerCombatFeatureStateChangeEvent event) {
        final Player player = event.getPlayer();
        final Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isEmpty()) {
            return;
        }

        final Role role = roleManager.getRole(player).orElse(null);
        if (role == null) {
            return;
        }

        final RoleBuild build = gamerBuildsOptional.get().getActiveBuilds().get(role.getName());
        if (build == null) {
            return;
        }

        final Gamer gamer = this.clientManager.search().online(player).getGamer();
        if (event.isActive()) {
            build.getActiveSkills().stream().filter(Objects::nonNull).forEach(skill -> skill.getSkill().trackPlayer(player, gamer));
        } else {
            build.getActiveSkills().stream().filter(Objects::nonNull).forEach(skill -> skill.getSkill().invalidatePlayer(player, gamer));
        }
    }

    @EventHandler
    public void onUseSkillWhileStunned(PlayerUseSkillEvent event) {
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        IChampionsSkill skill = event.getSkill();
        if (skill.ignoreNegativeEffects()) return;
        if (skill.canUseWhileStunned()) return;
        if (effectManager.hasEffect(player, EffectTypes.STUN)) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.stunned",
                    skill.getDisplayName().color(NamedTextColor.GREEN));
            event.setCancelled(true);
        }
    }

    @UpdateEvent
    public void processActiveToggleSkills() {
        skillManager.getObjects().values().forEach(skill -> {
            if (skill instanceof ActiveToggleSkill activeToggleSkill) {

                List<UUID> activeCopy = new ArrayList<>(activeToggleSkill.getActive());
                activeCopy.forEach(uuid -> {
                    Player player = Bukkit.getPlayer(uuid);
                    if (player != null) {
                        PlayerCanUseSkillEvent event = UtilServer.callEvent(new PlayerCanUseSkillEvent(player, activeToggleSkill));
                        if (event.isCancelled()) {
                            activeToggleSkill.cancel(player);
                            return;
                        }

                        if (!activeToggleSkill.process(player)) {
                            activeToggleSkill.cancel(player);
                        }
                    } else {
                        activeToggleSkill.getActive().remove(uuid);
                        activeToggleSkill.getUpdaterCooldowns().remove(uuid);
                    }
                });

            }
        });
    }

    /**
     * Process delayed cooldown skills, starting their cooldowns if the player is no longer using them.
     * <p>
     * Cleans up entries for offline or dead players, or if the player no longer can use the skill.
     */
    @UpdateEvent
    public void processDelayedCooldowns() {
        final Iterator<Map.Entry<UUID, DelayedEntry>> iterator = delayedCooldowns.entrySet().iterator();
        while (iterator.hasNext()) {
            final Map.Entry<UUID, DelayedEntry> entry = iterator.next();
            final @NotNull UUID uuid = entry.getKey();
            final @Nullable DelayedEntry delayed = entry.getValue();

            if (delayed == null) {
                iterator.remove();
                continue;
            }

            final @Nullable Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline() || player.isDead()) {
                iterator.remove();
                continue;
            }

            // if skill no longer usable by player, remove entry without starting cooldown
            if (!delayed.skill.canUse(player)) {
                iterator.remove();
                continue;
            }

            // if still using skill, skip; otherwise, start cooldown and remove entry
            if (!delayed.skill.isUsingSkill(player)) {
                cooldownManager.use(player,
                        delayed.skill.getName(),
                        delayed.skill.getCooldown(delayed.level),
                        delayed.skill.showCooldownFinished(),
                        true,
                        delayed.skill.isCancellable(),
                        delayed.skill::shouldDisplayActionBar,
                        delayed.skill.getPriority());

                iterator.remove();
            }
        }
    }

    /**
     * Helper class to store delayed cooldown skill entries.
     */
    @Data
    private static final class DelayedEntry {

        /**
         * The delayed cooldown skill.
         */
        final @NotNull CooldownSkill skill;

        /**
         * The level of the skill used.
         */
        final int level;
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
