package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.PROJECTILE)
public class GlacialBlade extends Skill implements PassiveSkill, CooldownSkill, ThrowableListener, DamageSkill {

    private double damage;
    private double damageIncreasePerLevel;
    private final List<Item> iceShards = new ArrayList<>();
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    GlacialBlade(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Glacial Blade";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.mage.glacial-blade.description", damage, cooldown);
    }

    public double getDamage(int level){
        return damage + ((level - 1) * damageIncreasePerLevel);
    }


    @EventHandler
    public void onSwing(PlayerInteractEvent event) {
        if (!SkillWeapons.isHolding(event.getPlayer(), SkillType.SWORD)) return;
        if (!event.getAction().isLeftClick()) return;
        if(event.useItemInHand() == Event.Result.DENY) return;

        Player player = event.getPlayer();
        int level = getLevel(player);
        if (level < 1) return;

        if(championsManager.getCooldowns().hasCooldown(player, getName())) return;

        if (!isObstructionNearby(player)) {
            ItemStack ghastTear = new ItemStack(Material.GHAST_TEAR);
            Item ice = player.getWorld().dropItem(player.getEyeLocation(), ghastTear);
            ice.getWorld().playSound(ice.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 2f);
            ice.setVelocity(player.getLocation().getDirection().multiply(2.5));
            championsManager.getThrowables().addThrowable(this, ice, player, getName(), 5000L);
            iceShards.add(ice);

            championsManager.getCooldowns().use(player, getName(), getCooldown(player, level), false, true, isCancellable());
        }
    }

    private boolean isObstructionNearby(Player player) {
        Location eyeLocation = player.getEyeLocation();
        Vector direction = eyeLocation.getDirection();

        for (double distance = 0; distance <= 3; distance += 0.2) {
            Location stepLocation = eyeLocation.clone().add(direction.multiply(distance));

            List<Entity> nearbyEntities = (List<Entity>) stepLocation.getWorld().getNearbyEntities(stepLocation, 0.2, 0.2, 0.2);
            if (!nearbyEntities.isEmpty()) {
                for (Entity entity : nearbyEntities) {
                    if (!entity.equals(player)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    @UpdateEvent
    public void onUpdate() {
        for (Item ice : new ArrayList<>(iceShards)) {
            if (!ice.isOnGround() && !ice.isDead() && ice.getTicksLived() < 1000) {
                Location iceLocation = ice.getLocation().add(0, 0.25, 0);
                ice.getWorld().spawnParticle(Particle.ITEM_SNOWBALL, iceLocation, 1);
            } else {
                ice.remove();
                iceShards.remove(ice);
            }
        }
    }

    @Override
    public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
        if (hit instanceof ArmorStand) {
            return;
        }

        Item iceItem = throwableItem.getItem();
        if (iceItem != null) {
            iceShards.remove(iceItem);
            iceItem.remove();
        }

        if (thrower instanceof Player damager) {
            int level = getLevel(damager);

            DamageEvent cde = new DamageEvent(hit,
                    damager,
                    null,
                    new SkillDamageCause(this).withBukkitCause(DamageCause.PROJECTILE),
                    getDamage(level),
                    "Glacial Blade");
            cde.setDamageDelay(0);
            damageEventProcessor.processDamageEvent(cde);
            hit.getWorld().playEffect(hit.getLocation(), Effect.DESTROY_BLOCK, Material.GLASS.createBlockData());
            damager.playSound(damager.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, SoundCategory.PLAYERS, 1.0F, 1.0F);

        }
    }
    @Override
    public Role getClassType() {
        return Role.MAGE;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_B;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    public void loadSkillConfig() {
        damage = getConfig("damage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Double.class);
    }
}