package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Swordsmanship: out of combat the knight builds charges, and the next melee hit they deal with a sword spends all of
 * them for extra damage. The hit runs on damage dealt at {@code HIGH}, where its listener ran. The charge loop ran
 * every 250 ms; it is now a background interaction on the tick input that acts every fifth tick. Charges are kept
 * through death, as the listener's map kept them.
 */
@Singleton
public class SwordsmanshipInteraction extends SkillInteraction<Swordsmanship> {

    static final ActorKey<Integer> CHARGES = ActorKey.keptOnDeath("swordsmanship:charges");

    private final ActorStateStore state;
    private final ClientManager clients;
    private final CooldownManager cooldowns;
    private final List<SkillInteraction<Swordsmanship>> background;

    @Inject
    SwordsmanshipInteraction(Swordsmanship skill, SkillLevelService levels, SkillCosts costs, ActorStateStore state,
                             ClientManager clients, CooldownManager cooldowns) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH, levels, costs);
        this.state = state;
        this.clients = clients;
        this.cooldowns = cooldowns;
        this.background = List.of(new Charge());
    }

    @Override
    public @NotNull List<SkillInteraction<Swordsmanship>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            strike(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void strike(Player player, int level, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (state.get(player.getUniqueId(), CHARGES).isEmpty()) return;
        if (!SkillWeapons.isHolding(player, SkillType.SWORD)) return;

        final int charge = state.remove(player.getUniqueId(), CHARGES).orElse(0);
        event.addModifier(new SkillDamageModifier.Flat(skill, skill.getDamage(charge, level)));
    }

    void addCharge(Player cur, int level) {
        final Integer current = state.get(cur.getUniqueId(), CHARGES).orElse(null);
        if (current == null) {
            state.set(cur.getUniqueId(), CHARGES, 0);
            return;
        }

        Gamer gamer = clients.search().online(cur).getGamer();
        // The out-of-combat time is read in milliseconds here, as the listener did
        if (!UtilTime.elapsed(gamer.getLastDamaged(), (long) skill.getTimeOutOfCombat(level))) return;
        if (!cooldowns.use(cur, skill.getName(), skill.getTimeBetweenCharges(level), false)) return;
        final int max = (int) skill.stat(cur, SkillStat.CHARGES, level);
        if (current < max) {
            final int charge = Math.min(max, current + 1);
            UtilMessage.message(cur, skill.getClassType().getDisplayName(), "champions.skill.knight.swordsmanship.charge", Component.text(String.valueOf(charge), NamedTextColor.YELLOW));
            state.set(cur.getUniqueId(), CHARGES, charge);
        }
    }

    /** Builds a charge each time the cooldown allows, while out of combat. */
    private final class Charge extends SkillInteraction<Swordsmanship> {

        private Charge() {
            super(SwordsmanshipInteraction.this.skill, InteractionInputs.TICK, SwordsmanshipInteraction.this.levels,
                    SwordsmanshipInteraction.this.costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % 5 == 0) { // the listener's loop ran every 250 ms
                addCharge(player, level);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
