package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.data;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileChain;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.projectile.Projectile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.RANGED;

/**
 * Wind Dagger's thrown sword: it flies straight until it hits something or its time runs out, and the first enemy it
 * hits takes the skill's damage.
 * <p>
 * The use's {@link ProjectileModifiers} decide whom it may hit: Pierce lets it fly on through more enemies at reduced
 * damage, Multishot's daggers share their hits so a target is hit by at most one of them, and Chain jumps each hit on
 * to nearby enemies.
 */
public class DaggerProjectile extends Projectile implements SkillProjectile {

    private final ItemDisplay display;
    private final double damage;
    private final Skill skill;
    private final DamageEventProcessor damageEventProcessor;
    private final ProjectileModifiers modifiers;
    private final Set<UUID> hits;
    private int struck;

    public DaggerProjectile(Player caster, double hitboxSize, Location location, long aliveTime, ItemStack sword,
                            double damage, Skill skill, DamageEventProcessor damageEventProcessor) {
        this(caster, hitboxSize, location, aliveTime, sword, damage, skill, damageEventProcessor,
                ProjectileModifiers.SINGLE);
    }

    public DaggerProjectile(Player caster, double hitboxSize, Location location, long aliveTime, ItemStack sword,
                            double damage, Skill skill, DamageEventProcessor damageEventProcessor,
                            ProjectileModifiers modifiers) {
        super(caster, hitboxSize, location, aliveTime);
        this.damage = damage;
        this.skill = skill;
        this.modifiers = modifiers;
        this.hits = modifiers.hitSet();
        this.display = location.getWorld().spawn(location, ItemDisplay.class, spawned -> {
            spawned.setItemStack(sword);
            spawned.setGlowing(false);

            Transformation transformation = spawned.getTransformation();
            transformation.getScale().set(0.5, 0.5, 1.0);
            transformation.getLeftRotation().rotateLocalX((float) Math.toRadians(90));
            transformation.getLeftRotation().rotateLocalY((float) Math.toRadians(45));
            transformation.getLeftRotation().rotateLocalZ(0f);
            spawned.setTransformation(transformation);
            spawned.setPersistent(false);

            spawned.setTeleportDuration(1);
            spawned.setInterpolationDuration(1);
        });
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected void onTick() {
        final Collection<Player> receivers = location.getNearbyPlayers(60);
        for (Location point : interpolateLine()) {
            Particle.SMALL_GUST.builder()
                    .count(1)
                    .speed(0)
                    .offset(0.1, 0.1, 0.1)
                    .location(point)
                    .receivers(receivers)
                    .spawn();
        }

        display.teleport(location.clone().setDirection(display.getLocation().getDirection()));
    }

    /**
     * A block stops the dagger. An enemy is struck, unless another dagger of the use already hit them; the dagger
     * stops there unless it still has pierces left.
     */
    @Override
    protected CollisionResult onCollide(RayTraceResult result) {
        // hit entities can only be living entities (non-armorstands) by default
        final Entity hit = result.getHitEntity();
        if (!(hit instanceof LivingEntity target)) {
            return CollisionResult.IMPACT;
        }
        if (!hits.add(target.getUniqueId())) {
            return CollisionResult.CONTINUE;
        }
        final double amount = modifiers.hitDamage(modifiers.damage(damage), struck++);
        caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, 1.0F, 2.0F);
        strike(target, amount);
        if (modifiers.chains() > 0) {
            ProjectileChain.jump(caster, target, amount, modifiers, hits, this::strike);
        }
        return struck > modifiers.pierces() ? CollisionResult.IMPACT : CollisionResult.CONTINUE;
    }

    @Override
    protected void onImpact(Location location, RayTraceResult result) {
        setMarkForRemoval(true);
        caster.getWorld().playSound(display.getLocation(), Sound.ITEM_TRIDENT_HIT, 1.0F, 2.0F);
    }

    private void strike(LivingEntity target, double amount) {
        damageEventProcessor.processDamageEvent(new DamageEvent(target,
                caster,
                null,
                new SkillDamageCause(skill).withCategory(RANGED),
                amount,
                skill.getName()));

        UtilMessage.message(target, skill.getClassType().getDisplayName(), "champions.skill.hit-by", Component.text(caster.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
        UtilMessage.message(caster, skill.getClassType().getDisplayName(), "champions.skill.hit-target", Translations.keyOrText(target.getName()).color(NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN));
    }

    public void remove() {
        display.remove();
        Particle.GUST.builder()
                .count(0)
                .speed(0)
                .offset(0.0, 0.0, 0.0)
                .location(location)
                .receivers(30)
                .spawn();
    }

    @Override
    public boolean isFinished() {
        return isMarkForRemoval() || isExpired();
    }

    @Override
    public void finish() {
        remove();
    }

    @Override
    public void discard() {
        remove();
    }
}
