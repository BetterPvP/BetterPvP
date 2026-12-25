package me.mykindos.betterpvp.champions.champions.skills.charges;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.cooldowns.Cooldown;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import me.mykindos.betterpvp.core.utilities.model.display.component.TimedComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Charges for a cooldown skill that has one use per cooldown of its own (CLANS-298): with {@code N} charges the
 * player can use it {@code N} times in a row, and one charge comes back each cooldown.
 * <p>
 * The skill's own cooldown, started through {@link SkillCosts} at its level with its floor, is the recharge timer of
 * the next charge, so anything that shortens, resets or reads the cooldown ({@link SkillCooldowns}, the stat lookup)
 * works on charges too. How many charges the skill holds is its {@link SkillStat#CHARGES} stat, 1 unless an override
 * raises it, read through the stat lookup.
 * <p>
 * A player's spent charges are kept here, beside the skill rather than in its chain, so a recharge carries on while
 * the player holds something else. They are refilled on death (the cooldown clears then too) and dropped on quit.
 * While charges are spent the action bar shows the skill with one square per charge and the time to the next.
 */
@Singleton
public class SkillCharges implements Listener {

    /** The spent charges of one skill of one player. */
    private static final class Pool {
        private int spent;
        private int max;
        private @Nullable DisplayObject<Component> bar;
    }

    private final SkillCosts costs;
    private final CooldownManager cooldowns;
    private final SkillStatService stats;
    private final SkillLevelService levels;
    private final ClientManager clients;
    private final Map<UUID, Map<Skill, Pool>> pools = new ConcurrentHashMap<>();

    @Inject
    SkillCharges(SkillCosts costs, CooldownManager cooldowns, SkillStatService stats, SkillLevelService levels,
                        ClientManager clients) {
        this.costs = costs;
        this.cooldowns = cooldowns;
        this.stats = stats;
        this.levels = levels;
        this.clients = clients;
    }

    /**
     * @return how many charges the skill holds for the player: its {@link SkillStat#CHARGES} stat, at least 1
     */
    public int getMaxCharges(@NotNull Player player, @NotNull Skill skill) {
        return Math.max(1, (int) stats.apply(player, skill, SkillStat.CHARGES, 1));
    }

    /**
     * @return how many charges the player can use right now
     */
    public int getCharges(@NotNull Player player, @NotNull Skill skill) {
        return Math.max(0, getMaxCharges(player, skill) - spent(player, skill));
    }

    /**
     * Whether the player has spent some of the skill's charges here, but not all of them.
     */
    public boolean hasChargeLeft(@NotNull Player player, @NotNull Skill skill) {
        final Map<Skill, Pool> own = pools.get(player.getUniqueId());
        final Pool pool = own == null ? null : own.get(skill);
        return pool != null && pool.spent < getMaxCharges(player, skill);
    }

    /**
     * Pays for a use with a charge: refused (telling the player the skill is cooling down) when none is left,
     * otherwise the energy is spent as usual, a charge is used, and the recharge starts if it isn't running yet.
     *
     * @param skill a {@link CooldownSkill}
     */
    public @NotNull SkillCosts.Outcome pay(@NotNull Player player, @NotNull Skill skill, int level) {
        final CooldownSkill cooldownSkill = (CooldownSkill) skill;
        final int max = getMaxCharges(player, skill);
        if (spent(player, skill) >= max) {
            costs.onCooldown(player, cooldownSkill);
            return SkillCosts.Outcome.REFUSED;
        }
        if (!costs.payEnergy(player, skill, level)) {
            return SkillCosts.Outcome.REFUSED;
        }
        final Pool pool = pools.computeIfAbsent(player.getUniqueId(), id -> new ConcurrentHashMap<>())
                .computeIfAbsent(skill, key -> new Pool());
        pool.spent++;
        pool.max = max;
        if (!cooldowns.hasCooldown(player, skill.getName())) {
            startRecharge(player, cooldownSkill, level, pool);
        }
        return SkillCosts.Outcome.PAID;
    }

    /**
     * Gives back every spent charge; the recharge cooldown is left to {@link SkillCooldowns}.
     *
     * @return whether any charge was spent
     */
    public boolean refill(@NotNull Player player, @NotNull Skill skill) {
        final Map<Skill, Pool> own = pools.get(player.getUniqueId());
        final Pool pool = own == null ? null : own.remove(skill);
        return pool != null && pool.spent > 0;
    }

    /**
     * Gives a charge back to every player whose recharge has run out, and starts the next one while any are still
     * spent.
     */
    @UpdateEvent
    public void recharge() {
        pools.forEach((id, own) -> {
            final Player player = Bukkit.getPlayer(id);
            if (player == null) {
                pools.remove(id);
                return;
            }
            own.entrySet().removeIf(entry -> recharge(player, entry.getKey(), entry.getValue()));
        });
        pools.values().removeIf(Map::isEmpty);
    }

    /**
     * @return whether the pool is full again (or the player no longer has the skill), so it can go
     */
    private boolean recharge(@NotNull Player player, @NotNull Skill skill, @NotNull Pool pool) {
        if (cooldowns.hasCooldown(player, skill.getName())) {
            return false;
        }
        pool.spent--;
        if (pool.spent <= 0) {
            return true;
        }
        final int level = levels.getEffectiveLevel(player, skill);
        return level <= 0 || !startRecharge(player, (CooldownSkill) skill, level, pool);
    }

    private boolean startRecharge(@NotNull Player player, @NotNull CooldownSkill skill, int level,
                                  @NotNull Pool pool) {
        if (!costs.startCooldown(player, skill, level, null)) {
            return false;
        }
        final DisplayObject<Component> bar = new TimedComponent(stats.getCooldown(player, skill, level) + 1.5, false,
                gamer -> skill.shouldDisplayActionBar(gamer) ? render(player, (Skill) skill, pool) : null);
        final var actionBar = clients.search().online(player).getGamer().getActionBar();
        if (pool.bar != null) {
            actionBar.remove(pool.bar);
        }
        pool.bar = bar;
        actionBar.add(skill.getPriority(), bar);
        return true;
    }

    private @NotNull Component render(@NotNull Player player, @NotNull Skill skill, @NotNull Pool pool) {
        final int spent = Math.max(0, Math.min(pool.spent, pool.max));
        Component line = Component.empty().append(skill.getDisplayName().color(NamedTextColor.WHITE)
                        .decorate(TextDecoration.BOLD))
                .append(Component.space())
                .append(Component.text("■".repeat(pool.max - spent), NamedTextColor.GREEN))
                .append(Component.text("■".repeat(spent), NamedTextColor.RED));
        final Cooldown cooldown = cooldowns.getAbilityRecharge(player, skill.getName());
        if (cooldown != null && cooldown.getRemaining() > 0) {
            line = line.append(Component.text(String.format(" %.1fs", cooldown.getRemaining()), NamedTextColor.WHITE));
        }
        return line;
    }

    private int spent(@NotNull Player player, @NotNull Skill skill) {
        final Map<Skill, Pool> own = pools.get(player.getUniqueId());
        final Pool pool = own == null ? null : own.get(skill);
        return pool == null ? 0 : pool.spent;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        pools.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pools.remove(event.getPlayer().getUniqueId());
    }
}
