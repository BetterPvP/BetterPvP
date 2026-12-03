package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.FireSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareArrowSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.locale.Translations;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.WeakHashMap;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.FIRE;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;


@Singleton
@SkillTags(SkillTag.AREA)
public class NapalmArrow extends PrepareArrowSkill implements ThrowableListener, FireSkill, OffensiveSkill {

    private double baseBurnDuration;
    private double burnDurationIncreasePerLevel;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double baseDuration;
    private double durationIncreasePerLevel;
    private double velocityMultiplier;
    private double yComponentVelocityMultiplier;
    private int damageDelay;
    private int numFlames;
    private final WeakHashMap<UUID, Arrow> napalmArrows = new WeakHashMap<>();
    private final Random random = new Random();
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    NapalmArrow(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Napalm Arrow";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(SkillStat.DURATION, this::getDuration, level);
        Component burnDuration = getValueComponent(SkillStat.DURATION, this::getBurnDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component ignites = Translations.component("champions.skill.effect.ignites.name").color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.napalm-arrow.description", duration, burnDuration, cooldown, ignites);
    }

    public double getBurnDuration(int level) {
        return baseBurnDuration + ((level - 1) * burnDurationIncreasePerLevel);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.BOW;
    }

    private void doNapalm(Player player, Location arrowLocation, int level) {
        World world = arrowLocation.getWorld();
        List<Item> fireItems = new ArrayList<>();

        for (int i = 0; i < numFlames; i++) {
            Item fire = world.dropItem(arrowLocation.add(0.0D, 0.0D, 0.0D), new ItemStack(Material.BLAZE_POWDER));
            ThrowableItem throwableItem = new ThrowableItem(this, fire, player, getName(), (long) (stat(player, SkillStat.DURATION, getDuration(level)) * 1000L));
            throwableItem.setRemoveInWater(true);
            throwableItem.setCanHitFriendlies(false);
            championsManager.getThrowables().addThrowable(throwableItem);

            double x = (random.nextDouble() - 0.5) * velocityMultiplier;
            double y = random.nextDouble() * yComponentVelocityMultiplier;
            double z = (random.nextDouble() - 0.5) * velocityMultiplier;
            fire.setVelocity(new Vector(x, y, z));

            fireItems.add(fire);
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                if (fireItems.isEmpty()) {
                    this.cancel();
                    return;
                }

                fireItems.removeIf(item -> item.isDead() || !item.isValid());

                if (!fireItems.isEmpty()) {
                    Item randomFire = fireItems.get(random.nextInt(fireItems.size()));
                    world.spawnParticle(Particle.LAVA, randomFire.getLocation(), 0);
                }
            }
        }.runTaskTimer(champions, 0L, 1L);
    }

    @Override
    public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
        if (hit instanceof ArmorStand) {
            return;
        }

        if (hit.equals(thrower)) {
            return;
        }

        if (thrower instanceof Player damager) {
            int level = getLevel(damager);

            DamageEvent cde = new DamageEvent(hit,
                    damager,
                    null,
                    new SkillDamageCause(this).withBukkitCause(FIRE),
                    stat(damager, SkillStat.DAMAGE, getDamage(level)),
                    "Napalm Arrow");
            cde.setDamageDelay(damageDelay);
            damageEventProcessor.processDamageEvent(cde);
            if (!cde.isCancelled()) {
                UtilEntity.setFire(hit, damager, (long) stat(damager, SkillStat.DURATION, getBurnDuration(level)) * 1000L);
            }
        }
    }

    @Override
    public boolean activate(Player player, int level) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2.5F, 2.0F);
        active.add(player.getUniqueId());
        return true;
    }

    @Override
    public void onHit(Player damager, LivingEntity target, int level) {
        //ignore
    }

    @EventHandler
    public void onArrowDamage(DamageEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (!(event.getProjectile() instanceof Arrow arrow)) return;
        if (!napalmArrows.containsValue(arrow)) return;

        int level = getLevel(player);
        if (level > 0) {
            UtilServer.runTaskLater(champions, () -> event.getDamagee().setFireTicks((int) (stat(player, SkillStat.DURATION, getBurnDuration(level)) * 20)), 1);
        }
    }

    @EventHandler
    public void onArrowHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Arrow arrow)) return;
        if (!(arrow.getShooter() instanceof Player player)) return;
        if (!napalmArrows.containsValue(arrow)) return;

        int level = getLevel(player);
        if (level > 0) {
            Location arrowLocation = arrow.getLocation();

            player.getWorld().playSound(arrowLocation, Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 2.0F);
            doNapalm(player, arrowLocation, level);

            arrow.remove();
            UtilServer.runTaskLater(champions, () -> napalmArrows.remove(player.getUniqueId()), 1);
        }
    }

    @Override
    public void processEntityShootBowEvent(EntityShootBowEvent event, Player player, int level, Arrow arrow) {
        napalmArrows.put(player.getUniqueId(), arrow);
        arrow.setFireTicks(200);
    }

    @UpdateEvent
    public void updateArrowTrail() {
        Iterator<Map.Entry<UUID, Arrow>> iterator = napalmArrows.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Arrow> entry = iterator.next();
            Arrow arrow = entry.getValue();
            if (arrow.isDead() || !arrow.isValid()) {
                iterator.remove();
            } else {
                displayTrail(arrow.getLocation());
            }
        }
    }

    @Override
    public void displayTrail(Location location) {
        new ParticleBuilder(Particle.FLAME)
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }

    @Override
    public Action[] getActions() {
        return SkillActions.LEFT_CLICK;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseBurnDuration = getConfig("baseBurnDuration", 1.0, Double.class);
        burnDurationIncreasePerLevel = getConfig("burnDurationIncreasePerLevel", 0.5, Double.class);
        baseDamage = getConfig("baseDamage", 1.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.0, Double.class);
        baseDuration = getConfig("baseDuration", 3.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        velocityMultiplier = getConfig("velocityMultiplier", 0.4, Double.class);
        yComponentVelocityMultiplier = getConfig("yComponentVelocityMultiplier", 1.0, Double.class);
        damageDelay = getConfig("damageDelay", (int) DamageCause.DEFAULT_DELAY, Integer.class);
        numFlames = getConfig("numFlames", 75, Integer.class);
    }
}