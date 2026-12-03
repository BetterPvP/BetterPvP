
package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.types.BowChargeSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import static org.bukkit.entity.AbstractArrow.PickupStatus.DISALLOWED;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.PROJECTILE)
public class Barrage extends BowChargeSkill implements Listener, PassiveSkill, DamageSkill, OffensiveSkill {
    private final DisplayObject<Component> actionBarComponent = ChargeData.getActionBar(this, charging);
    private final List<Arrow> arrows = new ArrayList<>();
    private double arrowDamage;
    private int numArrowsIncreasePerLevel;
    private int numArrows;
    private double arrowDamageIncreasePerLevel;
    private double spread;
    private final Random random = new Random();
    private static final double FULL_CHARGE_VELOCITY = 3.0;

    @Inject
    Barrage(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Barrage";
    }

    @Override
    public Component[] getDescription(int level) {
        Component chargePerSecond = getValueComponent(this::getChargePerSecond, level, 100, 0).append(Component.text("%"));
        Component numArrows = getValueComponent(this::getNumArrows, level, 0);
        Component arrowDamage = getValueComponent(this::getArrowDamage, level);
        return Translations.componentLines("champions.skill.ranger.barrage.description", chargePerSecond, numArrows, arrowDamage);
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }

    public int getNumArrows(int level) {
        return numArrows + ((level - 1) * numArrowsIncreasePerLevel);
    }

    public double getArrowDamage(int level){
        return arrowDamage + ((level - 1) * arrowDamageIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        charging.remove(event.getPlayer());
    }

    @EventHandler
    public void onShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!(event.getProjectile() instanceof Arrow arrow)) return;

        int level = getLevel(player);
        if (hasSkill(player)) {
            ChargeData barrageData = charging.get(player);

            if (barrageData != null) {
                double charge = barrageData.getCharge();
                int numberOfArrows = (int)(Math.pow(charge, 2) * getNumArrows(level));
                Location headLocation = player.getLocation().add(0, player.getEyeHeight(), 0);

                new BukkitRunnable() {
                    int arrowsSpawned = 0;

                    @Override
                    public void run() {
                        if (arrowsSpawned >= numberOfArrows || !player.isOnline()) {
                            this.cancel();
                            return;
                        }
                        Vector direction = player.getLocation().getDirection().normalize().multiply(FULL_CHARGE_VELOCITY);

                        double xOffset = (random.nextDouble() - 0.5) * spread;
                        double yOffset = (random.nextDouble() - 0.5) * spread;
                        double zOffset = (random.nextDouble() - 0.5) * spread;
                        Location spawnLocation = headLocation.clone().add(xOffset, yOffset, zOffset);

                        Arrow additionalArrow = player.getWorld().spawn(spawnLocation, Arrow.class);
                        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.0F, 1.0F);

                        additionalArrow.setShooter(player);
                        additionalArrow.setVelocity(direction);
                        additionalArrow.setDamage(getArrowDamage(level));
                        arrows.add(additionalArrow);
                        additionalArrow.setPickupStatus(DISALLOWED);

                        arrowsSpawned++;
                    }
                }.runTaskTimer(champions, 0L, 1L);
            }
        }
        charging.remove(player);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(DamageEvent event) {
        if (!(event.getProjectile() instanceof Arrow arrow)) return;
        if (!(event.getDamager() instanceof Player player)) return;
        int level = getLevel(player);
        if (level <= 0) return;

        if (arrows.contains(arrow)) {
            event.setDamage(getArrowDamage(level));
            event.addReason(getName());
        }
    }

    @UpdateEvent
    @Override
    public void updateCharge() {
        final Iterator<Player> iterator = charging.keySet().iterator();
        while (iterator.hasNext()) {
            final Player player = iterator.next();
            final ChargeData data = charging.get(player);
            if (player != null) {
                int level = getLevel(player);

                if (level <= 0) {
                    iterator.remove();
                    continue;
                }

                if (!isHolding(player)) {
                    iterator.remove();
                    continue;
                }

                Material mainhand = player.getInventory().getItemInMainHand().getType();
                if (mainhand == Material.BOW && player.getActiveItem().getType() == Material.AIR) {
                    iterator.remove();
                    continue;
                }

                if (mainhand == Material.CROSSBOW && player.getActiveItem().getType() == Material.AIR) {
                    CrossbowMeta meta = (CrossbowMeta) player.getInventory().getItemInMainHand().getItemMeta();
                    if (!meta.hasChargedProjectiles()) {
                        iterator.remove();
                    }
                    continue;
                }

                if (Footing.isInLiquid(player)) {
                    iterator.remove();
                    continue;
                }

                data.tick();
                data.tickSound(player);
            }
        }

        arrows.removeIf(arrow -> arrow.isOnGround() || !arrow.isValid() || arrow.isInsideVehicle());
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @Override
    public boolean isHolding(Player player) {
        return hasSkill(player) && UtilItem.isRanged(player.getInventory().getItemInMainHand());
    }

    @Override
    public boolean displayWhenUsed() {
        return false;
    }

    @Override
    public void loadSkillConfig() {
        arrowDamage = getConfig("arrowDamage", 1.0, Double.class);
        numArrows = getConfig("numArrows", 3, Integer.class);
        numArrowsIncreasePerLevel = getConfig("numArrowsIncreasePerLevel", 3, Integer.class);
        arrowDamageIncreasePerLevel = getConfig("arrowDamageIncreasePerLevel", 0.0, Double.class);
        spread = getConfig("spread", 3.0, Double.class);
    }
}
