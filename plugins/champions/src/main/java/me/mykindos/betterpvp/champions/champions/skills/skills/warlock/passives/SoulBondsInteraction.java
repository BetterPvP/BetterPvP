package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.events.PlayerCanUseSkillEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Soul Bonds, on dropping a weapon: toggles the bond on, for a start cost, or off. While it is on, energy drains every
 * tick, health flows from the healthiest ally in the radius to the most hurt, and melee hits heal the warlock.
 * <p>
 * It was an active toggle, run every tick by {@code SkillListener}. The tick and the melee hit are backgrounds here.
 * Being silenced, levitated, stunned or entering water still turns it off with the reason; that is checked on the
 * tick rather than when the effect lands.
 */
@Singleton
public class SoulBondsInteraction extends SkillInteraction<SoulBonds> {

    private static final ActorKey<Long> NEXT_AUDIO = ActorKey.of("soul_bonds:next_audio");

    private final Champions champions;
    private final EnergyService energy;
    private final EffectManager effects;
    private final ActorStateStore state;
    private final List<SkillInteraction<SoulBonds>> background;

    /** Health on its way to an ally, and when each ally last received some. Shared by every warlock, as before. */
    private final Map<UUID, Double> healthStored = new HashMap<>();
    private final Map<UUID, Long> lastHealTime = new HashMap<>();

    @Inject
    SoulBondsInteraction(SoulBonds skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                         EnergyService energy, EffectManager effects, ActorStateStore state, ToggleDrops drops) {
        super(skill, InteractionInputs.DROP_ITEM, levels, costs);
        this.champions = champions;
        this.energy = energy;
        this.effects = effects;
        this.state = state;
        this.background = List.of(new Bond(), new LifeSteal());
        addStartCondition(drops.weaponDropped());
    }

    @Override
    public @NotNull List<SkillInteraction<SoulBonds>> getBackground() {
        return background;
    }

    @Override
    protected boolean firesUseEvent() {
        return true; // a toggle is used like an active skill
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (skill.isActive(player)) {
            skill.cancel(player, null);
            return InteractionResult.Success.ADVANCE;
        }

        state.set(player.getUniqueId(), SoulBonds.ACTIVE, true);
        state.remove(player.getUniqueId(), NEXT_AUDIO);
        final float startCost = (float) skill.stat(player, SkillStat.ENERGY, skill.getEnergyStartCost(level));
        if (energy.use(player, skill.getName(), startCost, false)) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.warlock.soul-bonds.on",
                    Translations.component("champions.skill.toggle.on").color(NamedTextColor.GREEN));
        }
        player.updateInventory();
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * One tick of an active bond.
     *
     * @return the reason it turned off, or null if it is still on; an empty reason turns it off without one
     */
    @Nullable String bond(Player player, int level) {
        return bond(player, level, 1);
    }

    /**
     * One tick of an active bond.
     *
     * @param links how many of the most hurt allies the bond feeds each pulse: 1, or 2 with Chain of Souls (CLANS-304)
     * @return the reason it turned off, or null if it is still on; an empty reason turns it off without one
     */
    @Nullable String bond(Player player, int level, int links) {
        if (UtilServer.callEvent(new PlayerCanUseSkillEvent(player, skill)).isCancelled()) {
            return "";
        }
        if (!skill.canUseInLiquid() && Footing.isInWater(player)) {
            return "Water";
        }
        if (!skill.canUseWhileSilenced() && effects.hasEffect(player, EffectTypes.SILENCE)) {
            return "Silenced";
        }
        if (!skill.canUseWhileLevitating() && effects.hasEffect(player, EffectTypes.LEVITATION)) {
            return "Levitating";
        }
        if (!skill.canUseWhileStunned() && effects.hasEffect(player, EffectTypes.STUN)) {
            return "Stunned";
        }

        final long now = System.currentTimeMillis();
        if (state.get(player.getUniqueId(), NEXT_AUDIO).orElse(0L) < now) {
            player.getWorld().playSound(player.getLocation(), Sound.PARTICLE_SOUL_ESCAPE, 0.5F, 0.75F);
            state.set(player.getUniqueId(), NEXT_AUDIO, now + 1000);
        }

        if (!energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)) {
            return "";
        }
        transfer(player, level, skill.stat(player, SkillStat.RADIUS, skill.getRadius(level)), links);
        return null;
    }

    /**
     * Moves health from the healthiest of the bond to its most hurt: to the {@code links} most hurt, one after the
     * other, each from whoever is healthiest by then.
     */
    void transfer(Player caster, int level, double distance, int links) {
        final List<KeyValue<Player, EntityProperty>> nearby = UtilPlayer.getNearbyPlayers(caster, caster.getLocation(), distance, EntityProperty.FRIENDLY);
        caster.getWorld().spawnParticle(Particle.SOUL, caster.getLocation().add(0, 1.0, 0), 1, 0.1, 0.1, 0.1, 0);
        final List<Player> bonded = new ArrayList<>();
        bonded.add(caster);
        for (KeyValue<Player, EntityProperty> keyValue : nearby) {
            Player player = keyValue.getKey();
            bonded.add(player);
            player.getWorld().spawnParticle(Particle.SOUL, player.getLocation().add(0, 1.0, 0), 1, 0.1, 0.1, 0.1, 0);
        }

        // Nobody is fed twice in a pulse, nor fed by the bond right after giving to it
        final Set<Player> fed = new HashSet<>();
        final Set<Player> gave = new HashSet<>();
        for (int link = 0; link < links; link++) {
            Player highestHealthPlayer = caster;
            double highestHealth = caster.getHealth();
            // The caster is the most hurt until someone is found more hurt, as Soul Bonds always had it
            final boolean casterSkipped = fed.contains(caster) || gave.contains(caster);
            Player lowestHealthPlayer = casterSkipped ? null : caster;
            double lowestHealth = casterSkipped ? Double.MAX_VALUE : caster.getHealth();

            for (Player p : bonded) {
                double health = p.getHealth();
                boolean maxHealth = health == UtilPlayer.getMaxHealth(p);

                if (health > highestHealth) {
                    highestHealth = health;
                    highestHealthPlayer = p;
                }
                if (!maxHealth && !fed.contains(p) && !gave.contains(p) && health < lowestHealth) {
                    lowestHealth = health;
                    lowestHealthPlayer = p;
                }
            }
            if (lowestHealthPlayer == null) {
                // Everyone hurt has been fed this pulse
                return;
            }
            fed.add(lowestHealthPlayer);

            final double healthDifference = highestHealth - lowestHealth;
            final double healthToTransfer = healthDifference * skill.getHealMultiplier(level);
            if (healthDifference >= 2 && (highestHealthPlayer.getHealth() - healthToTransfer) > 2) {
                final long currentTime = System.currentTimeMillis();
                final long lastHeal = lastHealTime.getOrDefault(lowestHealthPlayer.getUniqueId(), 0L);
                if (currentTime - lastHeal > (skill.getHealSpeed(level) * 1000L)) {
                    highestHealthPlayer.setHealth(highestHealthPlayer.getHealth() - healthToTransfer);
                    gave.add(highestHealthPlayer);
                    healthStored.put(lowestHealthPlayer.getUniqueId(), healthToTransfer * skill.getReceiveMultiplier(level));
                    lastHealTime.put(lowestHealthPlayer.getUniqueId(), currentTime);
                    trail(highestHealthPlayer, lowestHealthPlayer, skill.getHealSpeed(level));
                }
            }
        }
    }

    /**
     * @return the health on its way to this player, if any
     */
    @Nullable Double stored(@NotNull Player player) {
        return healthStored.get(player.getUniqueId());
    }

    private void trail(Player source, Player target, double speed) {
        new BukkitRunnable() {
            final Location currentLocation = source.getLocation().add(0, 1.5, 0);

            @Override
            public void run() {
                if (!target.isOnline() || !healthStored.containsKey(target.getUniqueId()) || target.isDead()) {
                    healthStored.remove(target.getUniqueId());
                    cancel();
                    return;
                }

                Vector direction = target.getLocation().add(0, 1.5, 0).subtract(currentLocation).toVector().normalize().multiply(speed);
                currentLocation.add(direction);
                source.getWorld().spawnParticle(Particle.SOUL, currentLocation, 1, 0.1, 0.1, 0.1, 0);

                if (currentLocation.distance(target.getLocation().add(0, 1.5, 0)) <= speed) {
                    double healthToAdd = healthStored.remove(target.getUniqueId());
                    target.setHealth(Math.min(target.getHealth() + healthToAdd, UtilPlayer.getMaxHealth(target)));
                    target.getWorld().spawnParticle(Particle.HEART, target.getLocation().add(0, 1.5, 0), 5, 0.5, 0.5, 0.5, 0);
                    cancel();
                }
            }
        }.runTaskTimer(champions, 1L, 1L);
    }

    /** Heals the warlock on a melee hit while the bond is on. */
    boolean lifeSteal(Player damager, int level, DamageEvent event) {
        if (!skill.isActive(damager)) return false;
        if (!event.isDamageeLiving() || event.getLivingDamagee() == null) return false;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return false;

        UtilEntity.health(damager, skill.getHealOnHit(level));
        damager.getWorld().spawnParticle(Particle.HEART, damager.getLocation().add(0, 1.5, 0), 2, 0.3, 0.3, 0.3, 0);
        return true;
    }

    /**
     * @param links how many of the most hurt allies the bond feeds each pulse
     * @return the bond's backgrounds, with the bond feeding {@code links} allies: Chain of Souls' (CLANS-304)
     */
    @NotNull List<SkillInteraction<SoulBonds>> linking(int links) {
        return List.of(new Bond(links), background.get(1));
    }

    /** The bond, every tick while it is on. */
    private final class Bond extends SkillInteraction<SoulBonds> {

        /** How many of the most hurt allies it feeds each pulse. */
        private final int links;

        private Bond() {
            this(1);
        }

        private Bond(int links) {
            super(SoulBondsInteraction.this.skill, InteractionInputs.TICK,
                    SoulBondsInteraction.this.levels, SoulBondsInteraction.this.costs);
            this.links = links;
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
            if (skill.isActive(player)) {
                final String reason = bond(player, level, links);
                if (reason != null) {
                    skill.cancel(player, reason.isEmpty() ? null : reason);
                }
            }
            return InteractionResult.Success.ADVANCE;
        }
    }

    /** Healing on melee hits while the bond is on. */
    private final class LifeSteal extends SkillInteraction<SoulBonds> {

        private LifeSteal() {
            super(SoulBondsInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_HIGHEST,
                    SoulBondsInteraction.this.levels, SoulBondsInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                lifeSteal(player, level, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
