package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

/**
 * Immolate, toggled by dropping a weapon. While it is on, every tick costs energy and keeps the mage fast, strong,
 * fire resistant and vulnerable, and every tenth of a second they drop a flame that sets alight the first enemy that
 * touches it (one already burning is left be). Each flame is its own {@link ThrowableListener} carrying the level it
 * was dropped at. The burn time goes through the stat lookup.
 * <p>
 * Not catching fire stays a listener ({@code SkillsFeature} registers it, since this interaction is one): there is no
 * interaction input for an entity combusting.
 */
@Singleton
public class ImmolateInteraction extends MageToggleInteraction<Immolate> implements Listener {

    private final ThrowableHandler throwables;

    @Inject
    ImmolateInteraction(Immolate skill, SkillLevelService levels, SkillCosts costs, EnergyService energy,
                        EffectManager effects, ToggleDrops drops, ThrowableHandler throwables) {
        super(skill, levels, costs, energy, effects, drops);
        this.throwables = throwables;
    }

    @Override
    protected boolean process(@NotNull Player player, int level) {
        if (skill.due(player, "audio", 1000)) {
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_LAVA_EXTINGUISH, 0.3F, 0.0F);
        }
        if (skill.due(player, "fire", 100)) {
            dropFlame(player, level);
        }

        if (!energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)) {
            return false;
        }
        effects.addEffect(player, EffectTypes.SPEED, skill.getName(), skill.getSpeedStrength(), 1250, true);
        effects.addEffect(player, EffectTypes.FIRE_RESISTANCE, skill.getName(), 1, 1250, true);
        effects.addEffect(player, EffectTypes.STRENGTH, skill.getName(), skill.getStrengthLevel(), 1250, true);
        effects.addEffect(player, EffectTypes.VULNERABILITY, skill.getName(), skill.getVulnerabilityStrength(), 1250, true);
        return true;
    }

    private void dropFlame(Player player, int level) {
        final Item fire = player.getWorld().dropItem(player.getLocation().add(0.0D, 0.5D, 0.0D), new ItemStack(Material.BLAZE_POWDER));
        final ThrowableItem throwableItem = new ThrowableItem(new Flame(level), fire, player, skill.getName(),
                (long) (skill.getFireTrailDuration(level) * 1000L));
        throwableItem.setRemoveInWater(true);
        throwables.addThrowable(throwableItem);
        fire.setVelocity(new Vector((Math.random() - 0.5D) / 3.0D, Math.random() / 3.0D, (Math.random() - 0.5D) / 3.0D));
        player.getWorld().spawnParticle(Particle.FLAME, player.getLocation(), 10, 0.5, 0.5, 0.5, 0.05);
    }

    @EventHandler
    public void onCombust(EntityCombustEvent event) {
        if (event.getEntity() instanceof Player player && skill.isActive(player)) {
            event.setCancelled(true);
        }
    }

    /** One flame of the trail, with the level it was dropped at. */
    private final class Flame implements ThrowableListener {

        private final int level;

        private Flame(int level) {
            this.level = level;
        }

        @Override
        public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
            if (!(thrower instanceof Player damager) || hit.getFireTicks() > 0) {
                return;
            }
            UtilEntity.setFire(hit, thrower,
                    (long) (1000L * skill.stat(damager, SkillStat.DURATION, skill.getFireTickDuration(level))));
        }
    }
}
