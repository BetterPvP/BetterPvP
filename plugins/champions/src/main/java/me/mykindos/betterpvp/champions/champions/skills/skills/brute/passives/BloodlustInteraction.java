package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Animals;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Bloodlust: each kill heals the brute and adds a stack of Strength and Speed, up to the cap, for a few seconds.
 * Kills of animals, or of anything a player spawned, don't count. The brute is told when the stacks run out.
 * <p>
 * The kill stays a listener: core's kill input credits only the vanilla killer, while Bloodlust credits the damage
 * log's last damager, which is who landed a killing skill or effect. The stacks are kept in the actor scope through
 * death, as the listener's maps kept them, and their expiry, which its updater checked every 500 ms, runs on the tick
 * input every tenth tick. Duration and healing go through the stat lookup.
 */
@Singleton
public class BloodlustInteraction extends SkillInteraction<Bloodlust> implements Listener {

    /** The brute's stacks, and when they run out. */
    static final ActorKey<Stacks> STACKS = ActorKey.keptOnDeath("bloodlust:stacks");

    /** Stacks of Bloodlust and when they end. */
    static final class Stacks {
        int strength;
        long until;
    }

    private final DamageLogManager damageLogManager;
    private final EffectManager effects;
    private final ClientManager clients;
    private final ActorStateStore state;

    @Inject
    BloodlustInteraction(Bloodlust skill, SkillLevelService levels, SkillCosts costs,
                         DamageLogManager damageLogManager, EffectManager effects, ClientManager clients,
                         ActorStateStore state) {
        super(skill, InteractionInputs.TICK, levels, costs);
        this.damageLogManager = damageLogManager;
        this.effects = effects;
        this.clients = clients;
        this.state = state;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (Bukkit.getCurrentTick() % 10 == 0) {
            expire(player);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /** A kill by the brute (see the class comment for why this is a listener). */
    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        final LivingEntity entity = event.getEntity();
        if (UtilEntity.isPlayerSpawned(entity)) return;
        if (entity instanceof Animals) return;

        final DamageLog lastDamager = damageLogManager.getLastDamager(entity);
        if (lastDamager == null) return;
        if (!(lastDamager.getDamager() instanceof Player player)) return;

        final int level = levels.getEffectiveLevel(player, skill);
        if (level > 0) {
            kill(player, level);
        }
    }

    void kill(Player player, int level) {
        final Stacks stacks = state.get(player.getUniqueId(), STACKS).orElseGet(Stacks::new);
        stacks.strength = Math.min(stacks.strength + 1, skill.getMaxStacks(level));
        final long duration = (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L);
        stacks.until = System.currentTimeMillis() + duration;
        state.set(player.getUniqueId(), STACKS, stacks);

        effects.addEffect(player, player, EffectTypes.STRENGTH, skill.getName(), stacks.strength, duration, true);
        effects.addEffect(player, player, EffectTypes.SPEED, skill.getName(), stacks.strength, duration, true);
        final double healed = UtilEntity.health(player, skill.stat(player, SkillStat.HEALING, skill.getHealth(level)));
        clients.search().online(player).getStatContainer().incrementStat(ClientStat.HEAL_BLOODLUST, healed);

        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.brute.bloodlust.entered",
                Component.text(String.valueOf(stacks.strength), NamedTextColor.YELLOW));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIFIED_PIGLIN_ANGRY, 2.0F, 0.6F);
    }

    /** Ends the brute's stacks once they have run out. */
    void expire(Player player) {
        final Stacks stacks = state.get(player.getUniqueId(), STACKS).orElse(null);
        if (stacks == null || System.currentTimeMillis() <= stacks.until) {
            return;
        }
        state.remove(player.getUniqueId(), STACKS);
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.brute.bloodlust.ended",
                Component.text(String.valueOf(stacks.strength), NamedTextColor.YELLOW));
    }
}
