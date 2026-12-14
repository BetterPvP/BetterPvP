package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.data.WreathData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Wreath, on right click with a sword: spend a charge to send a line of evoker fangs forward, hurting and slowing the
 * enemies it reaches and healing the warlock for each. Charges come back one at a time while the player has Wreath
 * equipped, whatever they hold.
 * <p>
 * The listener skill refused a use with no charges in {@code canUse}; here that is {@link #beforeCosts}. Its recharge
 * loop ran every 100 ms for every tracked player; it is now a background interaction on the tick input, which acts
 * every second tick so the pace is the same. The damage goes through {@link SkillStat#DAMAGE} and the slow through
 * {@link SkillStat#DURATION}.
 */
@Singleton
public class WreathInteraction extends SkillInteraction<Wreath> {

    private final Champions champions;
    private final CooldownManager cooldowns;
    private final EffectManager effects;
    private final ClientManager clients;
    private final DamageEventProcessor damageEventProcessor;
    private final ActorStateStore state;
    private final List<SkillInteraction<Wreath>> background;

    @Inject
    WreathInteraction(Wreath skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                      CooldownManager cooldowns, EffectManager effects, ClientManager clients,
                      DamageEventProcessor damageEventProcessor, ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.cooldowns = cooldowns;
        this.effects = effects;
        this.clients = clients;
        this.damageEventProcessor = damageEventProcessor;
        this.state = state;
        this.background = List.of(new Recharge());
    }

    @Override
    public @NotNull List<SkillInteraction<Wreath>> getBackground() {
        return background;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        final WreathData data = state.get(player.getUniqueId(), Wreath.CHARGES).orElse(null);
        if (data != null && data.getCharges() > 0) {
            return null;
        }

        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.warlock.wreath.no-charges", skill.getDisplayName().color(NamedTextColor.GREEN));
        return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final WreathData data = state.get(player.getUniqueId(), Wreath.CHARGES).orElse(null);
        if (data == null) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }

        final int curCharges = data.getCharges();
        fangs(player, level);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_RAVAGER_ATTACK, 2.0f, 1.8f);

        if (curCharges >= skill.getMaxCharges(level)) {
            cooldowns.use(player, skill.getName(), skill.stat(player, SkillStat.COOLDOWN, skill.getRechargeSeconds(level)), false, true, true);
        }

        data.setCharges(curCharges - 1);
        return InteractionResult.Success.ADVANCE;
    }

    private void fangs(Player player, int level) {
        final Location startPos = player.getLocation().clone().subtract(player.getLocation().clone().getDirection());
        startPos.setY(Math.ceil(startPos.getY()));
        final Vector vector = startPos.clone().getDirection();
        vector.setY(0);
        final Location loc = startPos.clone().subtract(0, 1, 0).add(vector);
        final Set<LivingEntity> targets = new HashSet<>();
        final double damage = skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level));
        final long slow = (long) (skill.stat(player, SkillStat.DURATION, skill.getSlowDuration(level)) * 1000);

        final BukkitTask runnable = new BukkitRunnable() {
            @Override
            public void run() {
                loc.add(vector);

                if ((!BlockKinds.airFoliage(loc.getBlock())) && BlockKinds.solid(loc.getBlock())) {

                    loc.add(0.0D, 1.0D, 0.0D);
                    if ((!BlockKinds.airFoliage(loc.getBlock())) && BlockKinds.solid(loc.getBlock())) {
                        cancel();
                        return;
                    }
                }

                if (loc.getBlock().getType().name().contains("DOOR")) {
                    cancel();
                    return;
                }

                if ((loc.clone().add(0.0D, -1.0D, 0.0D).getBlock().getType() == Material.AIR)) {
                    loc.add(0.0D, -1.0D, 0.0D);
                }

                if (loc.distance(startPos) > 20) {
                    cancel();
                }

                EvokerFangs fangs = (EvokerFangs) player.getWorld().spawnEntity(loc, EntityType.EVOKER_FANGS);
                final List<LivingEntity> hit = UtilEntity.getNearbyEnemies(player, fangs.getLocation(), 1.5);
                for (LivingEntity target : hit) {
                    if (targets.contains(target)) {
                        continue;
                    }

                    DamageEvent dmg = new DamageEvent(target,
                            player,
                            null,
                            new SkillDamageCause(skill),
                            damage,
                            skill.getName());
                    damageEventProcessor.processDamageEvent(dmg);
                    effects.addEffect(target, player, EffectTypes.SLOWNESS, skill.getSlowStrength(), slow);
                    double actualHeal = UtilEntity.health(player, skill.getHealthPerEnemyHit(level));
                    clients.search().online(player).getStatContainer().incrementStat(ClientStat.HEAL_WREATH, actualHeal);
                }
                targets.addAll(hit);
            }

        }.runTaskTimer(champions, 0, 1);
        UtilServer.runTaskLater(champions, runnable::cancel, 60);
    }

    private void notifyCharges(Player player, int charges) {
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.warlock.wreath.charges", Component.text(String.valueOf(charges), NamedTextColor.YELLOW));
    }

    /** Gives back a charge each time the recharge cooldown has run out, up to the most the level allows. */
    private final class Recharge extends SkillInteraction<Wreath> {

        private Recharge() {
            super(WreathInteraction.this.skill, InteractionInputs.TICK, WreathInteraction.this.levels,
                    WreathInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % 2 != 0) {
                return InteractionResult.Success.ADVANCE; // the listener's loop ran every 100 ms
            }
            recharge(player, level);
            return InteractionResult.Success.ADVANCE;
        }
    }

    void recharge(@NotNull Player player, int level) {
        final WreathData data = state.get(player.getUniqueId(), Wreath.CHARGES).orElse(null);
        if (data == null || data.getCharges() >= skill.getMaxCharges(level)) {
            return;
        }

        if (!cooldowns.use(player, skill.getName(), skill.stat(player, SkillStat.COOLDOWN, skill.getRechargeSeconds(level)), false, true, true)) {
            return; // not enough time has passed
        }

        data.addCharge();
        notifyCharges(player, data.getCharges());
    }
}
