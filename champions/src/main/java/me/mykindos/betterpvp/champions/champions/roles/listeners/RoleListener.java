package me.mykindos.betterpvp.champions.champions.roles.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.ApplyBuildEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.DeleteBuildEvent;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.roles.RoleSoundProvider;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeCause;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.death.events.CustomDeathMessageEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.function.Function;

@Singleton
@BPvPListener
public class RoleListener implements Listener {

    private final RoleManager roleManager;
    private final ClientManager clientManager;
    private final BuildManager buildManager;
    private final RoleSoundProvider soundProvider;
    private final CombatFeaturesService combatFeaturesService;

    @Inject
    RoleListener(RoleManager roleManager, ClientManager clientManager, BuildManager buildManager,
                        RoleSoundProvider soundProvider, CombatFeaturesService combatFeaturesService) {
        this.roleManager = roleManager;
        this.clientManager = clientManager;
        this.buildManager = buildManager;
        this.soundProvider = soundProvider;
        this.combatFeaturesService = combatFeaturesService;
    }

    @EventHandler
    public void onLeave(PlayerQuitEvent event) {
        roleManager.cleanUp(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        roleManager.refreshRole(event.getPlayer(), RoleChangeCause.JOIN_BOOTSTRAP);
    }

    @EventHandler
    public void onRemove(EntityRemoveEvent event) {
        if (event.getEntity() instanceof LivingEntity livingEntity)  {
            roleManager.cleanUp(livingEntity);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRoleChange(RoleChangeEvent event) {
        final LivingEntity livingEntity = event.getLivingEntity();

        if (!(livingEntity instanceof Player player)) {
            return;
        }

        livingEntity.getWorld().playSound(livingEntity.getLocation(), Sound.ENTITY_HORSE_ARMOR, 2.0F, 1.09F);
        if (!shouldShowRoleChangeMessage(player, event.getCause())) {
            return;
        }

        Role role = event.getRole();
        if (role == null) {
            UtilMessage.message(player, "core.prefix.class", "champions.class.armor-none", Translations.component("champions.class.none").color(NamedTextColor.GREEN));
        } else {
            UtilMessage.message(player, "core.prefix.class", "champions.class.equipped", role.getDisplayName().color(NamedTextColor.GREEN));
            UtilMessage.message(player, equipMessage(player, role));
        }
    }

    @EventHandler
    public void onApplyBuild(ApplyBuildEvent event) {
        Player player = event.getPlayer();
        final Role role = roleManager.getRole(player).orElse(null);
        if (event.getNewBuild().getRole() == role && combatFeaturesService.isActive(player)) {
            UtilMessage.message(player, equipMessage(player, role));
        }
    }

    @EventHandler
    public void onDeleteBuild(DeleteBuildEvent event) {
        Player player = event.getPlayer();
        final Role role = roleManager.getRole(player).orElse(null);
        if (event.getRoleBuild().getRole() == role && combatFeaturesService.isActive(player)) {
            UtilMessage.message(player, equipMessage(player, role));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void damageSound(DamageEvent pre) {
        pre.setSoundProvider(soundProvider);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onDeath(CustomDeathMessageEvent event) {
        final Function<LivingEntity, Component> def = event.getNameFormat();
        event.setNameFormat(entity -> {
            Component name = def.apply(entity);
            final Optional<Role> roleOpt = roleManager.getRole(entity);
            if (roleOpt.isPresent()) {
                final Role role = roleOpt.get();
                final TextColor color = role == Role.ASSASSIN ? TextColor.color(0xA06540) : NamedTextColor.WHITE;

                final Key atlas = Key.key("items");
                final Key spriteKey = Key.key("item/" + role.getChestplate().key().value());
                final Component prefix = Component.object(ObjectContents.sprite(atlas, spriteKey)).color(color);
                name = Component.join(JoinConfiguration.spaces(), prefix, name);
            }
            return name;
        });
    }

    @EventHandler
    public void onArmourChange(PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.OFF_HAND || !event.getAction().isRightClick()) return;

        Player player = event.getPlayer();
        ItemStack mainhand = player.getInventory().getItemInMainHand();
        Gamer gamer = clientManager.search().online(player).getGamer();

        if (UtilItem.isArmour(mainhand.getType())) {
            Material armorType = player.getInventory().getItem(mainhand.getType().getEquipmentSlot()).getType();

            if (armorType != Material.AIR && gamer.isInCombat()) {
                UtilMessage.message(player, "core.prefix.class", "champions.class.no-hotswap");
                event.setUseItemInHand(Event.Result.DENY);
            }
        }
    }

    public Component equipMessage(Player player, Role role) {
        Optional<GamerBuilds> gamerBuildsOptional = buildManager.getObject(player.getUniqueId().toString());
        if (gamerBuildsOptional.isPresent()) {
            GamerBuilds builds = gamerBuildsOptional.get();

            RoleBuild build = builds.getActiveBuilds().get(role.getName());
            if (build != null) {
                return build.getBuildComponent();
            }
        }
        return Component.empty();
    }

    private boolean shouldShowRoleChangeMessage(Player player, RoleChangeCause cause) {
        return cause == RoleChangeCause.KIT_SELECTOR
                || cause == RoleChangeCause.EXTERNAL
                || combatFeaturesService.isActive(player);
    }

}


