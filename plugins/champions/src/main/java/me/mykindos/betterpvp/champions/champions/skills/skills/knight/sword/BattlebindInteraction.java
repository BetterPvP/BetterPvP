package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.BattlebindChains;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.BattlebindProjectile;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.listeners.effects.RootedListener;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Battlebind, on right click with a sword: throw a chained sword that binds the first enemy it hits in place. The
 * listener skill's {@code activate}, unchanged.
 * <p>
 * <b>Why this is still a listener.</b> The thrown sword is a projectile of the skill's own, and the chains it leaves
 * hold a target that is not the knight. Their flight and the chains (ticked every tick), and letting others still move
 * a bound target (a velocity handler), are not inputs of the knight's, so they stay here as they were. The launch path
 * moves onto CLANS-218's shared projectile launch once that lands.
 */
@Singleton
public class BattlebindInteraction extends SkillInteraction<Battlebind> implements Listener {

    private final WeakHashMap<Player, BattlebindProjectile> data = new WeakHashMap<>();
    private final WeakHashMap<LivingEntity, BattlebindChains> bound = new WeakHashMap<>();
    private final DamageEventProcessor damageEventProcessor;
    private final EffectManager effects;

    @Inject
    BattlebindInteraction(Battlebind skill, SkillLevelService levels, SkillCosts costs,
                          DamageEventProcessor damageEventProcessor, EffectManager effects) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.damageEventProcessor = damageEventProcessor;
        this.effects = effects;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.0F, 2.0F);

        BattlebindProjectile existing = data.remove(player);
        if (existing != null) {
            existing.remove();
        }

        ItemStack swordItem = player.getInventory().getItemInMainHand();
        Location swordLocation = player.getEyeLocation();
        BattlebindProjectile data = new BattlebindProjectile(
                player,
                skill.getHitboxSize(),
                swordLocation,
                (long) (skill.getAirDuration() * 1000),
                swordItem,
                skill,
                this,
                level
        , damageEventProcessor);
        data.redirect(player.getLocation().getDirection().multiply(skill.getSpeed()));

        this.data.put(player, data);
        return InteractionResult.Success.ADVANCE;
    }
    /**
     * Wraps whoever the chain caught in what is left of it and pins them there.
     */
    public void bind(Player caster, LivingEntity target, int level) {
        final long duration = (long) (skill.getBindDuration(level) * 1000);

        BattlebindChains existing = bound.remove(target);
        if (existing != null) {
            existing.release();
        }

        effects.addEffect(target, caster, EffectTypes.ROOTED, skill.getName(), level, duration);
        bound.put(target, new BattlebindChains(target, duration));
    }
    /**
     * Battlebind pins its target down, but it does not make them immovable to everyone else - the
     * point of chaining someone is that their allies and enemies can still knock them around. Runs at
     * {@link EventPriority#MONITOR} purely to get the last word after
     * {@link RootedListener} has cancelled the velocity.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onBoundVelocity(CustomEntityVelocityEvent event) {
        if (!event.isCancelled() || !RootedListener.CANCEL_REASON.equals(event.getCancelReason())) {
            return;
        }

//        if (event.getVelocityType() == VelocityType.KNOCKBACK) {
//            return;
//        }

        if (event.getSource() == null || event.getSource() == event.getEntity()) {
            return;
        }

        if (!bound.containsKey(event.getEntity())) {
            return;
        }

        event.setCancelled(false);
        event.setCancelReason(null);
    }
    @UpdateEvent
    public void tick() {
        Iterator<Map.Entry<Player, BattlebindProjectile>> iterator = data.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<Player, BattlebindProjectile> entry = iterator.next();
            Player player = entry.getKey();
            BattlebindProjectile data = entry.getValue();

            if (data == null) {
                iterator.remove();
                continue; // no data?
            }

            if (player == null || !player.isOnline() || !skill.hasSkill(player) || data.isMarkForRemoval() || data.isExpired()) {
                data.remove();
                iterator.remove();
                continue; // Remove if no player is not online, no skill, or expired
            }

            data.tick();
        }

        Iterator<Map.Entry<LivingEntity, BattlebindChains>> chainIterator = bound.entrySet().iterator();
        while (chainIterator.hasNext()) {
            BattlebindChains chains = chainIterator.next().getValue();
            chains.tick();
            if (chains.isFinished()) {
                chainIterator.remove();
            }
        }
    }
}
