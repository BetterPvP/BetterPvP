package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Ride, on right click with a sword: summon a horse to ride for a few seconds. The listener skill's {@code canUse},
 * which refused a second horse while the first was alive, is {@link #beforeCosts}.
 * <p>
 * <b>Why this is still a listener.</b> Summoned horses outlive the click and belong to no one's input: a horse is
 * removed when its time is up (checked every 500 ms), when someone other than its owner hits it, and when its rider
 * gets off. Those are events about the horse, not inputs of the knight, so they stay handlers here, over the same map
 * of horses the skill kept, which survives the owner's death as it did.
 */
@Singleton
public class RideInteraction extends SkillInteraction<Ride> implements Listener {

    private final WeakHashMap<Player, HorseData> horseData = new WeakHashMap<>();

    @Inject
    RideInteraction(Ride skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        HorseData data = horseData.get(player);
        if (data != null) {
            Horse horse = data.getHorse();
            if (!horse.isDead()) {
                UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.knight.ride.already-summoned");
                return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
            }
        }
        return null;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_0, 2.0f, 1f);

        Horse horse = player.getWorld().spawn(player.getLocation(), Horse.class);
        horse.setTamed(true);
        horse.setOwner(player);
        horse.setColor(Horse.Color.WHITE);
        horse.setStyle(Horse.Style.NONE);
        horse.setJumpStrength(1.5D);
        horse.getInventory().setArmor(new ItemStack(Material.LEATHER_HORSE_ARMOR));
        horse.getInventory().setSaddle(new ItemStack(Material.SADDLE));
        AttributeInstance horseSpeed = horse.getAttribute(Attribute.MOVEMENT_SPEED);
        if (horseSpeed != null) {
            horseSpeed.setBaseValue(0.35D);
        }
        horse.addPassenger(player);
        long calculatedLifespan = (long) (skill.getLifespan() + (level - 1)) * 1000;
        HorseData data = new HorseData(horse, System.currentTimeMillis(), calculatedLifespan);
        horseData.put(player, data);
        return InteractionResult.Success.ADVANCE;
    }

    @UpdateEvent(delay = 500)
    public void removeHorses() {
        Set<Player> toRemove = new HashSet<>();

        for (Map.Entry<Player, HorseData> data : horseData.entrySet()) {
            Player player = data.getKey();
            Horse horse = data.getValue().getHorse();

            if (horse == null) {
                toRemove.add(player);
            } else if (horse.isDead() || UtilTime.elapsed(data.getValue().getSpawnTime(), data.getValue().getLifespan())) {
                horse.remove();
                toRemove.add(player);
            }
        }

        for (Player player : toRemove) {
            horseData.remove(player);
        }
    }
    private static class HorseData {

        @Getter
        private final long lifespan;

        @Getter
        private final Horse horse;

        @Getter
        private final long spawnTime;

        private boolean wasKilled = false;  // Add this field

        public HorseData(Horse horse, long spawnTime, long lifespan) {
            this.horse = horse;
            this.spawnTime = spawnTime;
            this.lifespan = lifespan; // Store lifespan
        }


        public boolean wasKilled() {
            return wasKilled;
        }

        public void setWasKilled(boolean wasKilled) {
            this.wasKilled = wasKilled;
        }
    }
    @EventHandler
    public void onHorseDamage(DamageEvent event) {
        if (!(event.getDamager() instanceof Player damager)) return;

        if (!(event.getDamagee() instanceof Horse damagee)) return;

        if (!(damagee.getOwner() instanceof Player owner)) return;

        if (damager.equals(owner)) {
            event.setCancelled(true);
            return;
        }

        HorseData data = horseData.get(owner);
        data.setWasKilled(true);
        damagee.remove();
        horseData.remove(owner);
        UtilMessage.message(owner, skill.getClassType().getDisplayName(), "champions.skill.knight.ride.horse-killed");
    }
    @EventHandler
    public void onPlayerDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player player && event.getDismounted() instanceof Horse horse) {
            HorseData data = horseData.get(player);
            if (data != null && data.getHorse().equals(horse)) {
                if (!data.wasKilled()) {
                    UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.knight.ride.horse-disappeared");
                }
                horse.remove();
                horseData.remove(player);
            }
        }
    }
}
