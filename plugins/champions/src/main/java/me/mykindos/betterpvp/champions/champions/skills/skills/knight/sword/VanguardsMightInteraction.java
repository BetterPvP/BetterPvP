package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.VanguardsMightAbilityPhase;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.VanguardsMightData;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.display.component.TimedComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Vanguard's Might, a channel on right click with a sword, in three phases. While the sword is raised (channelling),
 * damage taken is reduced and absorbed into a charge, which also grows on its own. When the sword comes down, or after
 * the block duration, the charge is transferred (a short cosmetic phase), and then becomes strength for up to the
 * maximum duration. The cooldown starts once the strength has run out.
 * <p>
 * The listener kept the phases in a map updated by two updaters, the raise time in a second map, absorbed damage in a
 * handler at {@code HIGHEST}, ended the transfer with a scheduled task, and started the cooldown when it saw the skill
 * was no longer in use. Here one running execution covers all three phases, with the phase data and the raise time in
 * its context; the transfer ends on a tick count; absorbing is a background interaction on damage taken at
 * {@code HIGHEST}; and the delayed cooldown starts when the execution ends. As {@code ChannelSkill}'s listeners did,
 * an interrupt (silence, stun, levitation, water) before the strength phase drops the charge and goes straight to the
 * strength phase, which then fails with "No Damage Absorbed".
 */
@Singleton
public class VanguardsMightInteraction extends SkillInteraction<VanguardsMight> {

    /** The execution lasts until the strength runs out. */
    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    /** How often the listener's action bar updater ran, which its per-update steps are measured in. */
    private static final long ACTION_BAR_UPDATE_DELAY = 50;  // In milliseconds

    /** The phase and charge of this use, which the skill's action bars read. */
    static final ChainKey<VanguardsMightData> DATA = ChainKey.of("vanguards_might.data");

    /** When the sword went up, while it is up during the channelling phase. */
    static final ChainKey<Long> RAISED_AT = ChainKey.ofLong("vanguards_might.raised_at");

    /** The tick the transfer phase ends on. */
    private static final ChainKey<Integer> TRANSFER_UNTIL = ChainKey.ofInt("vanguards_might.transfer_until");

    private final ClientManager clients;
    private final EffectManager effects;
    private final ChannelInterrupts interrupts;
    private final RunningSkills running;
    private final List<SkillInteraction<VanguardsMight>> background;

    @Inject
    VanguardsMightInteraction(VanguardsMight skill, SkillLevelService levels, SkillCosts costs,
                              ChannelInterrupts interrupts, ClientManager clients, EffectManager effects,
                              RunningSkills running) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.effects = effects;
        this.interrupts = interrupts;
        this.running = running;
        this.background = List.of(new Absorb());
    }

    @Override
    public @NotNull List<SkillInteraction<VanguardsMight>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        context.set(DATA, new VanguardsMightData(0f, VanguardsMightAbilityPhase.CHANNELING));
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final VanguardsMightData data = context.getOrNull(DATA);
        if (data == null) {
            return InteractionResult.Success.ADVANCE;
        }

        if (data.getPhase() != VanguardsMightAbilityPhase.STRENGTH_EFFECT && interrupts.interrupted(player, skill)) {
            context.remove(RAISED_AT);
            data.setCharge(0f);  // lets go straight to the failure msg
            data.setPhase(VanguardsMightAbilityPhase.STRENGTH_EFFECT);
        }

        if (data.getPhase() == VanguardsMightAbilityPhase.CHANNELING) {
            channel(player, context, data);
        }

        final Integer transferUntil = context.getOrNull(TRANSFER_UNTIL);
        if (data.getPhase() == VanguardsMightAbilityPhase.TRANSFERENCE && transferUntil != null
                && Bukkit.getCurrentTick() >= transferUntil) {
            data.setPhase(VanguardsMightAbilityPhase.STRENGTH_EFFECT);
        }

        updatePhase(player, level, data);

        final boolean strengthOver = data.getPhase() == VanguardsMightAbilityPhase.STRENGTH_EFFECT
                && data.isAlreadyAppliedStrengthEffectOrActionBar() && data.getStrengthEffectTimeLeft() <= 0d;
        return strengthOver ? InteractionResult.Success.ADVANCE : new InteractionResult.Running(UNTIL_STOPPED);
    }

    /** What the listener's channelling updater did, once per tick while the sword may be raised. */
    private void channel(Player player, InteractionContext context, VanguardsMightData data) {
        final Long raisedAt = context.getOrNull(RAISED_AT);

        // If they just started channeling, track the time they raised their hand
        if (player.isHandRaised() && raisedAt == null) {
            context.set(RAISED_AT, System.currentTimeMillis());
            return;
        }

        // If player stops blocking, move them to next phase
        if (!player.isHandRaised() && raisedAt != null) {
            startTransferencePhase(context, data);
            return;
        }

        final long blockDurationMillis = (long) (skill.getBlockDuration() * 1000L);
        final boolean hasTimedOut = raisedAt != null && UtilTime.elapsed(raisedAt, blockDurationMillis);

        // Automatically move to transference phase if the player has been blocking for too long
        if (player.isHandRaised() && hasTimedOut) {
            startTransferencePhase(context, data);
            return;
        }

        // If player reaches here, they are still channeling
        final Location loc = player.getLocation().add(0, 1, 0);
        spawnParticlesForSkill(loc, 1.2, 10, 0.5f);

        // lower pitch sounds more eerie
        player.getWorld().playSound(loc, Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.6f);
    }

    /**
     * Initiates transferring the player's charge gained from channeling into duration for the strength effect
     * phase. This phase acts as a tradeoff for this skill since the player has to wait to get the buff.
     */
    private void startTransferencePhase(InteractionContext context, VanguardsMightData data) {
        data.setPhase(VanguardsMightAbilityPhase.TRANSFERENCE);
        context.remove(RAISED_AT);

        // If no damage was absorbed, skip the transference phase and go straight to the strength effect phase
        if (data.getCharge() <= 0f) {
            data.setPhase(VanguardsMightAbilityPhase.STRENGTH_EFFECT);
            return;
        }

        // Once the transference phase ends, start the strength effect phase
        final int transferencePhaseDurationInTicks = (int) (skill.getTransferencePhaseDuration() * 20L);
        context.set(TRANSFER_UNTIL, Bukkit.getCurrentTick() + transferencePhaseDurationInTicks);
    }

    /** What the listener's action bar updater did each 50 ms: passive charging, the transfer bar and the strength. */
    private void updatePhase(Player player, int level, VanguardsMightData data) {
        final @NotNull VanguardsMightAbilityPhase phase = data.getPhase();

        if (phase.equals(VanguardsMightAbilityPhase.TRANSFERENCE)) {
            updateActionBarForTransferencePhase(data, player);

        } else if (phase.equals(VanguardsMightAbilityPhase.STRENGTH_EFFECT)) {
            if (data.isAlreadyAppliedStrengthEffectOrActionBar()) {
                final double delayInSeconds = ACTION_BAR_UPDATE_DELAY / 1000d;
                final double newTime = data.getStrengthEffectTimeLeft() - delayInSeconds;
                data.setStrengthEffectTimeLeft(Math.max(newTime, 0d));
                return;
            }

            applyStrengthEffectAndAddToActionBar(data, player, level);
            data.setAlreadyAppliedStrengthEffectOrActionBar(true);

        } else if (phase.equals(VanguardsMightAbilityPhase.CHANNELING)) {  // passive charging is done here
            final float chargePerSecondAsFloat = (float) skill.getPassiveChargePerSecond();
            final float ticksPerSecond = 1000f / ACTION_BAR_UPDATE_DELAY;
            final float additionalCharge = chargePerSecondAsFloat / ticksPerSecond;

            data.setCharge(data.getCharge() + additionalCharge);
        }
    }

    /**
     * Updates the transference charge, which is displayed cosmetically in the action bar, and plays the standard
     * "charging up" sound to tell the player that something is happening.
     */
    private void updateActionBarForTransferencePhase(@NotNull VanguardsMightData data, @NotNull Player player) {
        final float addedCharge = (float) (skill.getTransferencePhaseDuration() / 5f);
        float newCharge = data.getTransferenceCharge() + addedCharge;
        if (newCharge > 1f) {
            newCharge = 1f;  // Cap the charge at 1
        }

        data.setTransferenceCharge(newCharge);
        data.playChargeSound(player, data.getTransferenceCharge());
    }

    /**
     * Applies the strength effect after the transference phase, or, if no damage was absorbed, says so in the action
     * bar.
     */
    private void applyStrengthEffectAndAddToActionBar(@NotNull VanguardsMightData data, @NotNull Player player, int level) {
        final Gamer gamer = clients.search().online(player).getGamer();

        final SoundEffect soundEffectToPlay;
        final double calculatedCharge;

        if (data.getCharge() <= 0f) {
            soundEffectToPlay = new SoundEffect(Sound.BLOCK_BEACON_DEACTIVATE, 0.5f);  // failure sound
            calculatedCharge = 0.0;

            final TextComponent message = Component.text("No Damage Absorbed").color(NamedTextColor.DARK_RED);
            gamer.getActionBar().add(400, new TimedComponent(skill.getNoDamageAbsorbedMessageDuration(), true, gmr -> message));
        } else {
            soundEffectToPlay = new SoundEffect(Sound.BLOCK_ANVIL_LAND, 1.5f);  // success sound
            calculatedCharge = data.getCharge() * skill.getMaxStrengthDuration(level);
            final long strengthDuration = (long) (calculatedCharge * 1000L);

            effects.addEffect(player, player, EffectTypes.STRENGTH, skill.getName(), skill.getStrengthLevel(), strengthDuration, false);
            data.setStrengthEffectTimeLeft(calculatedCharge);

            spawnParticlesForSkill(player.getLocation(), 2.5, 40, 0.9f);
        }

        soundEffectToPlay.play(player.getLocation());

        data.setAlreadyAppliedStrengthEffectOrActionBar(true);
    }

    /**
     * Spawns particles around the player while they are channeling the skill or when the strength effect is applied.
     */
    private void spawnParticlesForSkill(Location loc, double radius, int points, float size) {
        final Color purpleColor = Color.fromRGB(255, 0, 255);

        final ParticleBuilder particleBuilder = Particle.DUST.builder()
                .offset(0, 0, 0)
                .color(purpleColor, size);

        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            double x = radius * Math.cos(angle);
            double z = radius * Math.sin(angle);

            particleBuilder
                    .location(loc.clone().add(x, -0.3, z))
                    .receivers(60, true)
                    .count(1)
                    .spawn();

            particleBuilder
                    .location(loc.clone().add(x, 1.2, z))
                    .receivers(60, true)
                    .count(1)
                    .spawn();
        }
    }

    /**
     * While channelling with the sword up, damage taken is reduced and added to the charge; thus, "absorbing" it.
     */
    void absorb(Player player, int level, DamageEvent event) {
        final InteractionContext context = running.context(player, skill).orElse(null);
        if (context == null || !context.has(RAISED_AT)) return;

        final @Nullable VanguardsMightData data = context.getOrNull(DATA);
        if (data == null) return;

        // 0 -> 1; if chargePerDamageTaken is 2.0, then rateAtDamageTaken will be 0.02
        final double rateAtDamageTaken = skill.getChargePerDamageTaken() / 100.0;
        final double addedCharge = event.getDamage() * rateAtDamageTaken;
        float newCharge = data.getCharge() + (float) addedCharge;

        data.setCharge(newCharge);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.8F, 2.0F);

        // executes last
        event.addModifier(new SkillDamageModifier.Multiplier(skill, (1.0 - skill.getDamageReduction(level)), -1000));
        event.setKnockback(false);
    }

    /** The shield shows while the sword is up in the channelling phase, as Defensive Stance's did. */
    @Override
    public @Nullable ItemStack blockingItem(@NotNull Player player, @NotNull InteractionContext context) {
        return context.has(RAISED_AT) ? ItemStack.of(Material.SHIELD) : null;
    }

    /** The channelling knight is hit. */
    private final class Absorb extends SkillInteraction<VanguardsMight> {

        private Absorb() {
            super(VanguardsMightInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST,
                    VanguardsMightInteraction.this.levels, VanguardsMightInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                absorb(player, level, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
