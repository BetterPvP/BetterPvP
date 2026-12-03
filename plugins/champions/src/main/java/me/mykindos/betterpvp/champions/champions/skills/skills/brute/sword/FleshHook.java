package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.Value;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargeSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CrowdControlSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.WeakHashMap;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@CustomLog
@SkillTags(SkillTag.PROJECTILE)
public class FleshHook extends ChargeSkill implements InteractSkill, CooldownSkill, ThrowableListener, DamageSkill, CrowdControlSkill {
    private final WeakHashMap<Player, Hook> hooks = new WeakHashMap<>();
    private final DisplayObject<Component> actionBarComponent = ChargeData.getActionBar(this, charging);
    private final DamageEventProcessor damageEventProcessor;

    private double damage;
    private double damageIncreasePerLevel;

    @Inject
    FleshHook(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Flesh Hook";
    }

    @Override
    public Component[] getDescription(int level) {
        Component charge = getValueComponent(this::getChargePerSecond, level, 100, 0, "%");
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.brute.flesh-hook.description",
                charge,
                damage,
                cooldown
        );
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        gamer.getActionBar().add(900, actionBarComponent);
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        gamer.getActionBar().remove(actionBarComponent);
    }

    public double getDamage(int level){
        return (damage + (damageIncreasePerLevel * (level-1)));
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public double getBaseCooldown(int level) {
        return (cooldown - (cooldownDecreasePerLevel * (level - 1)));
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public boolean shouldDisplayActionBar(Gamer gamer) {
        return !charging.containsKey(gamer.getPlayer()) && isHolding(gamer.getPlayer());
    }

    @UpdateEvent
    public void updateFleshHook() {
        // Hook particles
        final Iterator<Player> hookIterator = hooks.keySet().iterator();
        while (hookIterator.hasNext()) {
            final Player player = hookIterator.next();
            final Hook data = hooks.get(player);
            if (player == null) {
                hookIterator.remove();
                continue;
            }

            final ThrowableItem hook = data.getThrowable();
            final int level = getLevel(player);
            if (hook == null || hook.getItem() == null || !hook.getItem().isValid() || level <= 0) {
                hookIterator.remove();
                continue;
            }

            final Location location = hook.getItem().getLocation();
            Particle.CRIT.builder()
                    .count(3)
                    .speed(0)
                    .offset(0.2, 0.2, 0.2)
                    .location(location)
                    .receivers(60)
                    .spawn();

            new SoundEffect(Sound.ITEM_FLINTANDSTEEL_USE, 1.4F, 0.8F).play(location);
        }
    }

    public TickBehavior getTickBehavior(Player player, ChargeData data, int level) {
        Gamer gamer = championsManager.getClientManager().search().online(player).getGamer();
        if (!(isHolding(player) && gamer.isHoldingRightClick())) {
            return TickBehavior.USE;
        }
        return TickBehavior.TICK;
    }

    public boolean use(Player player, ChargeData data, int level) {
        UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.used", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        new SoundEffect(Sound.ENTITY_SPLASH_POTION_THROW, 2F, 0.8F).play(player.getLocation());

        final Item item = player.getWorld().dropItem(player.getEyeLocation(), new ItemStack(Material.TRIPWIRE_HOOK));
        final ThrowableItem throwable = new ThrowableItem(this, item, player, getName(), 10_000L, true);
        throwable.setCollideGround(true);
        throwable.setCanHitFriendlies(true);
        //default is 0.
        throwable.setCollisionRadius(0.6);
        championsManager.getThrowables().addThrowable(throwable);

        VelocityData velocityData = new VelocityData(player.getLocation().getDirection(), 1 + data.getCharge(), false, 0, 0.2, 20, false);
        UtilVelocity.velocity(item, player, velocityData);

        hooks.put(player, new Hook(throwable, data, level));
        return true;
    }

    @Override
    public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
        final Player player = (Player) thrower;
        if (!hooks.containsKey(player)) {
            return;
        }

        final Hook hookData = hooks.get(player);
        final int level = hookData.getLevel();

        final PlayerCanUseSkillEvent useEvent = new PlayerCanUseSkillEvent(player, this);
        UtilServer.callEvent(useEvent);
        if (useEvent.isCancelled()) {
            return;
        }

        // Velocity
        final Vector direction = player.getLocation().toVector().subtract(hit.getLocation().toVector()).normalize();
        final double strength = hookData.getThrowable().getItem().getVelocity().length();
        VelocityData velocityData = new VelocityData(direction, strength, false, 0, 0.6, 1, true, true);
        UtilVelocity.velocity(hit, thrower, velocityData, VelocityType.CUSTOM);

        // Damage
        final double damage = stat(player, SkillStat.DAMAGE, getDamage(level)) * hookData.getData().getCharge();
        DamageEvent ev = new DamageEvent(hit,
                player,
                null,
                new SkillDamageCause(this).withBukkitCause(PROJECTILE),
                damage,
                getName());
        damageEventProcessor.processDamageEvent(ev);

        // Cues
        UtilMessage.message(hit, getClassType().getDisplayName(), "champions.skill.brute.flesh-hook.pulled-by", Component.text(player.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
        UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.hit-target", Component.text(hit.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
        new SoundEffect(Sound.ENTITY_ARROW_HIT_PLAYER, 2f, 2f).play(player);

        throwableItem.getItem().remove();
        charging.remove(player);
        hooks.remove(player);
    }

    @Override
    public boolean isDelayedSkill() {
        return true;
    }

    @Override
    public boolean isUsingSkill(@NotNull Player player) {
        // still charging -> still using
        if (charging.containsKey(player)) return true;

        // if a hook exists and the throwable/item is valid -> still using
        final @Nullable Hook hook = hooks.get(player);
        if (hook == null) return false;

        final @Nullable ThrowableItem throwable = hook.getThrowable();
        if (throwable == null) return false;

        final @Nullable org.bukkit.entity.Item item = throwable.getItem();
        return item != null && item.isValid();
    }

    @Override
    public void loadSkillConfig() {
        damage = getConfig("damage", 5.0, Number.class).doubleValue();
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 1.0, Number.class).doubleValue();
    }

    @Value
    private static class Hook {
        ThrowableItem throwable;
        ChargeData data;
        int level;
    }
}
