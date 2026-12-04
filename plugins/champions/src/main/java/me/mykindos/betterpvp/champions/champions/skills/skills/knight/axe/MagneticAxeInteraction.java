package me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.AxeProjectile;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.utilities.UtilInventory;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.minecraft.util.Prediction;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import static me.mykindos.betterpvp.core.utilities.Resources.ItemModel.INVISIBLE;

/**
 * Magnetic Axe, on right click with an axe: throw the axe, which hits what it meets and flies back to the knight.
 * The listener skill's {@code activate}, unchanged.
 * <p>
 * <b>Why this is still a listener.</b> The axe is a projectile of the skill's own that flies, hits and comes back
 * whatever the knight does next, and holds the knight's real axe while a placeholder sits in their hotbar. Its flight
 * (ticked every tick) and the guards that hand the axe back or drop it (quit, death, teleport, inventory clicks and
 * drops of the placeholder) are not inputs of the knight's, so they stay here as they were. The launch path moves
 * onto CLANS-218's shared projectile launch once that lands.
 */
@Singleton
public class MagneticAxeInteraction extends SkillInteraction<MagneticAxe> implements Listener {

    private final ItemStack placeholderItem;
    private final Map<Player, List<AxeProjectile>> data = new HashMap<>();
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    MagneticAxeInteraction(MagneticAxe skill, SkillLevelService levels, SkillCosts costs, ItemFactory itemFactory,
                           DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        final BaseItem baseItem = new BaseItem("Magnetic Axe Placeholder",
                ItemView.builder().material(Material.STICK).itemModel(INVISIBLE).hideTooltip(true).build().get(),
                ItemGroup.MISC,
                ItemRarity.COMMON);
        this.placeholderItem = itemFactory.create(baseItem).createItemStack();
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return throwAxe(player, level, AxeProjectile::new);
    }

    /**
     * How a thrown axe is made: Magnetic Axe's own, or an override's ({@link BoomerangInteraction}).
     */
    @FunctionalInterface
    interface AxeFactory {
        @NotNull AxeProjectile create(Player caster, double hitboxSize, Location location, long aliveTime,
                                      ItemStack axe, int slot, double damage, double speed, MagneticAxe skill,
                                      DamageEventProcessor damageEventProcessor);
    }

    /**
     * Throws the held axe as the projectile {@code factory} makes. This skill keeps the real axe while it flies and
     * hands it back when it returns, whichever behaviour threw it.
     */
    @NotNull InteractionResult throwAxe(@NotNull Player player, int level, @NotNull AxeFactory factory) {
        if (!skill.isHolding(player)) return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);

        ItemStack axeItem = player.getInventory().getItemInMainHand();
        int slot = player.getInventory().getHeldItemSlot();
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.0F, 1.0F);

        player.getInventory().setItemInMainHand(placeholderItem);

        Vector perpendicularAxis = player.getLocation().getDirection().crossProduct(new Vector(0, 1, 0)).normalize();
        Location rightHandPosition = player.getLocation().add(0, 1, 0).add(perpendicularAxis.multiply(0.3));

        AxeProjectile projectile = factory.create(
                player,
                skill.getHitboxSize(),
                rightHandPosition,
                (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L),
                axeItem,
                slot,
                skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level)),
                skill.getSpeed(),
                skill, damageEventProcessor);

        Vector direction = player.getLocation().getDirection().normalize();
        direction.add(new Vector(0, Math.sin(Math.toRadians(8)), 0));
        direction.normalize().multiply(skill.getSpeed());
        projectile.redirect(direction);

        data.computeIfAbsent(player, key -> new ArrayList<>()).add(projectile);
        return InteractionResult.Success.ADVANCE;
    }

    /** @return the axes {@code player} has in flight */
    @NotNull List<AxeProjectile> thrown(@NotNull Player player) {
        return data.getOrDefault(player, List.of());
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
}
