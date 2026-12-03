package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.AxeProjectile;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilInventory;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.util.Prediction;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static me.mykindos.betterpvp.core.utilities.Resources.ItemModel.INVISIBLE;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.PROJECTILE)
public class MagneticAxe extends Skill implements InteractSkill, Listener, CooldownSkill, OffensiveSkill, DamageSkill {

    private final ItemFactory itemFactory;
    private final ItemStack placeholderItem;
    private final Map<Player, List<AxeProjectile>> data = new HashMap<>();
    private final DamageEventProcessor damageEventProcessor;

    private double baseDamage;
    private double damageIncreasePerLevel;
    private double duration;
    private double hitboxSize;
    private double speed;

    @Inject
    MagneticAxe(Champions champions, ChampionsManager championsManager, ItemFactory itemFactory, ItemRegistry registry,
                DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.itemFactory = itemFactory;

        final BaseItem baseItem = new BaseItem("Magnetic Axe Placeholder",
                ItemView.builder().material(Material.STICK).itemModel(INVISIBLE).hideTooltip(true).build().get(),
                ItemGroup.MISC,
                ItemRarity.COMMON);
        this.placeholderItem = itemFactory.create(baseItem).createItemStack();
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Magnetic Axe";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.magnetic-axe.description",
                damage,
                cooldown
        );
    }

    public double getSpeed() {
        return speed;
    }

    private double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    private double getDuration(int level) {
        return duration;
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - (level - 1d) * cooldownDecreasePerLevel;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public boolean activate(Player player, int level) {
        if (!isHolding(player)) return false;

        ItemStack axeItem = player.getInventory().getItemInMainHand();
        int slot = player.getInventory().getHeldItemSlot();
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.0F, 1.0F);

        player.getInventory().setItemInMainHand(placeholderItem);

        Vector perpendicularAxis = player.getLocation().getDirection().crossProduct(new Vector(0, 1, 0)).normalize();
        Location rightHandPosition = player.getLocation().add(0, 1, 0).add(perpendicularAxis.multiply(0.3));

        AxeProjectile projectile = new AxeProjectile(
                player,
                hitboxSize,
                rightHandPosition,
                (long) (stat(player, SkillStat.DURATION, getDuration(level)) * 1000L),
                axeItem,
                slot,
                stat(player, SkillStat.DAMAGE, getDamage(level)),
                getSpeed(),
                this, damageEventProcessor);

        Vector direction = player.getLocation().getDirection().normalize();
        direction.add(new Vector(0, Math.sin(Math.toRadians(8)), 0));
        direction.normalize().multiply(speed);
        projectile.redirect(direction);

        data.computeIfAbsent(player, key -> new ArrayList<>()).add(projectile);
        return true;
    }

    @UpdateEvent
    public void checkCollide() {
        Iterator<Map.Entry<Player, List<AxeProjectile>>> iterator = data.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<Player, List<AxeProjectile>> entry = iterator.next();
            Player player = entry.getKey();
            List<AxeProjectile> list = entry.getValue();

            // Despawn if player invalid
            if (player == null || !player.isOnline() || !player.isValid() || list.isEmpty()) {
                iterator.remove();
                list.forEach(AxeProjectile::remove);
                continue;
            }

            Iterator<AxeProjectile> dataIterator = list.iterator();
            while (dataIterator.hasNext()) {
                AxeProjectile projectile = dataIterator.next();

                if (projectile.isMarkForRemoval()) {
                    projectile.remove();
                    dataIterator.remove();
                    continue;
                }

                //if expired, return the axe
                if (projectile.isExpired()) {
                    dataIterator.remove();
                    projectile.remove();
                    projectile.setMarkForRemoval(true);
                    returnAxeToPlayer(player, projectile);
                    continue;
                }

                // Return to player if hit
                if (projectile.isImpacted() && projectile.getLocation().distanceSquared(player.getEyeLocation()) < 1.0) {
                    dataIterator.remove();
                    projectile.remove();
                    projectile.setMarkForRemoval(true);
                    returnAxeToPlayer(player, projectile);
                    continue;
                }

                projectile.tick();
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        returnAllAxesToPlayer(event.getPlayer());
    }

    @EventHandler
    public void onDeathTracker(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Location deathLocation = player.getLocation();

        List<AxeProjectile> axeList = data.remove(player);
        if (axeList != null) {
            for (AxeProjectile axeProjectile : axeList) {
                ItemStack originalAxe = axeProjectile.getItemStack();
                CraftPlayer craftPlayer = (CraftPlayer) player;
                craftPlayer.getHandle().drop(CraftItemStack.asNMSCopy(originalAxe), true, Prediction.SERVER_ONLY, true, true, item -> {
                            item.setVelocity(new Vector(0,0,0));
                            item.teleport(deathLocation);
                        });
                axeProjectile.remove();
                axeProjectile.setMarkForRemoval(true);
            }
        }
    }

    private void returnAllAxesToPlayer(Player player) {
        List<AxeProjectile> axeList = data.remove(player);
        if (axeList != null) {
            for (AxeProjectile axeProjectile : axeList) {
                returnAxeToPlayer(player, axeProjectile);
            }
        }
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        returnAllAxesToPlayer(player);
    }

    private void returnAxeToPlayer(Player player, AxeProjectile axeProjectile) {
        final ItemStack originalAxe = axeProjectile.getItemStack();
        final ItemStack slotItem = player.getInventory().getItem(axeProjectile.getSlot());

        if (slotItem != null && matches(slotItem)) {
            player.getInventory().setItem(axeProjectile.getSlot(), originalAxe);
        }

        axeProjectile.remove();
        axeProjectile.setMarkForRemoval(true);
    }

    private boolean matches(ItemStack itemStack) {
        if (itemStack == null) return false;
        return placeholderItem.isSimilar(itemStack);
    }

    @EventHandler
    public void onInventoryInteract(InventoryClickEvent event) {
        if (this.matches(event.getCurrentItem())) {
            event.setCancelled(true);
        }
        if (this.matches(event.getCursor())) {
            event.setCancelled(true);
        }

        if (event.getAction() != InventoryAction.HOTBAR_SWAP) return;
        if (event.getClickedInventory() == null) return;
        final int hotbarButton = event.getHotbarButton();
        if (hotbarButton == -1) {
            return;
        }

        final ItemStack hotbarItem = event.getClickedInventory().getItem(hotbarButton);
        if (this.matches(hotbarItem)) {
            event.setCancelled(true);
        }

    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (!this.matches(event.getItemDrop().getItemStack())) return;
        event.setCancelled(true);
    }

    //prevent this item from dropping on death
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Iterator<ItemStack> iterator = event.getPlayer().getInventory().iterator();

        UtilInventory.remove(event.getPlayer(), placeholderItem);
        while (iterator.hasNext()) {
            ItemStack current = iterator.next();
            if (this.matches(current)) {
                current.setAmount(0);
            }
        }
    }

    @Override
    public void loadSkillConfig() {
        baseDamage = getConfig("baseDamage", 5.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.5, Double.class);
        duration = getConfig("duration", 10.0, Double.class);
        hitboxSize = getConfig("hitboxSize", 0.4, Double.class);
        speed = getConfig("speed", 30.0, Double.class);
    }
}
