package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.RiposteData;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Riposte, a channel on right click with a sword: raise the sword within the window and the next melee hit is parried,
 * healing the knight and boosting their next melee hit for a while.
 * <p>
 * The listener kept the channelling players in {@code ChannelSkill}'s set and the time the sword went up in a map,
 * both checked by an updater, parried in a damage handler at {@code HIGHEST}, and kept the boost in a map consumed at
 * {@code NORMAL} and expired by a second updater. Here the channel is a running execution with the raise time in its
 * context, the parry is a background interaction on damage taken at {@code HIGHEST} that ends the channel, and the
 * boost is in the actor scope (dropped on death and quit, as the map was), consumed by a background interaction on
 * damage dealt at {@code NORMAL} and lost by one on the tick input.
 */
@Singleton
public class RiposteInteraction extends SkillInteraction<Riposte> {

    /** The channel lasts until the knight parries, lowers the sword, or holds it up past the window. */
    private static final long UNTIL_STOPPED = Long.MAX_VALUE;

    /** When the sword went up during this channel. */
    static final ChainKey<Long> RAISED_AT = ChainKey.ofLong("riposte.raised_at");

    /** Set on the channel once a hit was parried, which ends it. */
    static final ChainKey<Boolean> PARRIED = ChainKey.ofBoolean("riposte.parried");

    /** The boost a parry gave the next melee hit. */
    static final ActorKey<RiposteData> BOOST = ActorKey.of("riposte:boost");

    private final ClientManager clients;
    private final RunningSkills running;
    private final ActorStateStore state;
    private final List<SkillInteraction<Riposte>> background;

    @Inject
    RiposteInteraction(Riposte skill, SkillLevelService levels, SkillCosts costs, ChannelInterrupts interrupts,
                       ClientManager clients, RunningSkills running, ActorStateStore state) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.clients = clients;
        this.running = running;
        this.state = state;
        this.background = List.of(
                new Background(EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST, this::parry),
                new Background(EarlyDamageInputs.DAMAGE_DEALT_NORMAL, (player, context) -> {
                    final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
                    if (event != null) {
                        boost(player, event);
                    }
                }),
                new Background(InteractionInputs.TICK, (player, context) ->
                        loseBoost(player, context.getOrDefault(LEVEL, 1))));
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    public @NotNull List<SkillInteraction<Riposte>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 2.0f, 1.3f);

        Particle.LARGE_SMOKE.builder().location(player.getLocation().add(0, 0.25, 0)).receivers(20).speed(0).spawn();
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (context.has(PARRIED)) {
            return InteractionResult.Success.ADVANCE;
        }

        final Long raisedAt = context.getOrNull(RAISED_AT);
        if (player.isHandRaised() && raisedAt == null) {
            context.set(RAISED_AT, System.currentTimeMillis());
            return new InteractionResult.Running(UNTIL_STOPPED);
        }

        // A boost from an earlier parry holds the channel, as the listener's loop skipped boosted players
        if (state.get(player.getUniqueId(), BOOST).isPresent()) {
            return new InteractionResult.Running(UNTIL_STOPPED);
        }

        if (!player.isHandRaised() && raisedAt != null) {
            fail(player, level);
            return InteractionResult.Success.ADVANCE;
        }

        if (player.isHandRaised() && UtilTime.elapsed(raisedAt == null ? 0L : raisedAt, skill.getWindowMillis(level))) {
            fail(player, level);
            return InteractionResult.Success.ADVANCE;
        }
        return new InteractionResult.Running(UNTIL_STOPPED);
    }

    private void fail(Player player, int level) {
        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.failed", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        player.getWorld().playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 2.0f, 1.0f);
    }

    /** Parries a melee hit taken with the sword raised while channelling. */
    void parry(Player player, InteractionContext hit) {
        final DamageEvent event = hit.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event == null) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        final InteractionContext channel = running.context(player, skill).orElse(null);
        if (channel == null || channel.has(PARRIED)) return;
        if (event.getDamager() == null) return;
        if (!player.isHandRaised()) return;
        LivingEntity ent = event.getDamager();

        int level = channel.getOrDefault(LEVEL, 1);
        event.setKnockback(false);
        event.addModifier(new SkillDamageModifier.Multiplier(skill, 0));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 2.0f, 1.3f);

        double newHealth = skill.getHealing(level);
        double actualHeal = UtilEntity.health(player, newHealth);
        clients.search().online(player).getStatContainer().incrementStat(ClientStat.HEAL_RIPOSTE, actualHeal);

        UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.used", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        if (ent instanceof Player target) {
            UtilMessage.message(target, skill.getClassType().getDisplayName(), "champions.skill.knight.riposte.target-used", Component.text(player.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
        }

        channel.set(PARRIED, true);
        state.set(player.getUniqueId(), BOOST, new RiposteData(System.currentTimeMillis(), skill.getBonusDamage(level)));
    }

    /** Spends the boost on the knight's next melee hit. */
    void boost(Player player, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        final RiposteData data = state.remove(player.getUniqueId(), BOOST).orElse(null);
        if (data == null) return;

        event.addModifier(new SkillDamageModifier.Flat(skill, data.getBoostedDamage()));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 2.0f, 1.0f);
    }

    /** Takes away a boost that was not used in time. */
    void loseBoost(Player player, int level) {
        final RiposteData data = state.get(player.getUniqueId(), BOOST).orElse(null);
        if (data == null) return;
        if (UtilTime.elapsed(data.getBoostedAttackTime(), (long) (skill.getBonusDamageDuration(level) * 1000))) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.knight.riposte.lost-boost");
            player.getWorld().playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 2.0f, 1.0f);
            state.remove(player.getUniqueId(), BOOST);
        }
    }

    /** One of Riposte's handlers that runs beside the channel. */
    private final class Background extends SkillInteraction<Riposte> {

        private final BiConsumer<Player, InteractionContext> handler;

        private Background(InteractionInput input, BiConsumer<Player, InteractionContext> handler) {
            super(RiposteInteraction.this.skill, input, RiposteInteraction.this.levels, RiposteInteraction.this.costs);
            this.handler = handler;
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            handler.accept(player, context);
            return InteractionResult.Success.ADVANCE;
        }
    }
}
