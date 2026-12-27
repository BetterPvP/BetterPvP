package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import java.time.Duration;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.condition.ConditionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Hilt Smash, on right click with a sword: smash the entity clicked if it is close enough, slowing and damaging it, or
 * miss.
 * <p>
 * The listener skill was not an interact skill: it heard right clicks itself and fired its own use event, which is now
 * the use event every active skill on interactions fires.
 * <p>
 * <b>Why this is still a listener.</b> Core has no input for right clicking an entity, which is how Hilt Smash hits.
 * {@link #onEntityInteract} hears it, as the skill did, and sends it to the knight's sword chain as a right click with
 * the entity as its target; the plain right click the client sends after it is then skipped, as the skill skipped it.
 * As before, it cancels every right click on a living entity, whoever makes it.
 */
@Singleton
public class HiltSmashInteraction extends SkillInteraction<HiltSmash> implements Listener {

    /** Set when an entity right click was just sent on, so the plain click that follows it is not a second use. */
    static final ActorKey<Boolean> ENTITY_CLICK = ActorKey.of("hilt-smash:entity-click");

    private final DamageEventProcessor damageEventProcessor;
    private final EffectManager effects;
    private final ActorStateStore state;
    private final InteractionExecutor executor;
    private final ActiveInteractionTracker tracker;
    private final Provider<SkillChainProvider> chains;

    @Inject
    HiltSmashInteraction(HiltSmash skill, SkillLevelService levels, SkillCosts costs,
                         DamageEventProcessor damageEventProcessor, EffectManager effects, ActorStateStore state,
                         InteractionExecutor executor, ActiveInteractionTracker tracker,
                         Provider<SkillChainProvider> chains) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.damageEventProcessor = damageEventProcessor;
        this.effects = effects;
        this.state = state;
        this.executor = executor;
        this.tracker = tracker;
        this.chains = chains;
        // The plain click after an entity click was already used
        addStartCondition((actor, context) -> !context.has(InputMeta.TARGET)
                && state.remove(actor.getEntity().getUniqueId(), ENTITY_CLICK).isPresent()
                ? ConditionResult.fail() : ConditionResult.success());
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        smash(player, level, context.getOrNull(InputMeta.TARGET));
        return InteractionResult.Success.ADVANCE;
    }

    /** A right click on an entity (see the class comment for why this is a listener). */
    @EventHandler
    public void onEntityInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() == EquipmentSlot.OFF_HAND) return;
        if (!(event.getRightClicked() instanceof LivingEntity entity)) return;
        event.setCancelled(true);

        final Player player = event.getPlayer();
        if (!skill.isHolding(player) || levels.getEffectiveLevel(player, skill) <= 0) return;

        final ItemStack item = player.getInventory().getItemInMainHand();
        for (InteractionChain chain : chains.get().getChains(player, item)) {
            if (chain.binds(InteractionInputs.RIGHT_CLICK)) {
                state.set(player.getUniqueId(), ENTITY_CLICK, true, Duration.ofMillis(100));
                executor.processInput(player, InteractionInputs.RIGHT_CLICK, chain, null, item,
                        tracker.getActiveInteractions(), context -> context.set(InputMeta.TARGET, entity));
                return;
            }
        }
    }

    /**
     * @return the enemy smashed, or null on a miss
     */
    @Nullable LivingEntity smash(Player player, int level, @Nullable LivingEntity ent) {
        boolean withinRange = ent != null && UtilMath.offset(player, ent) <= skill.getHitDistance();
        boolean isFriendly = false;

        if (ent instanceof Player damagee) {
            isFriendly = UtilEntity.getRelation(player, damagee) == EntityProperty.FRIENDLY;
        }

        if (ent == null || !withinRange || isFriendly) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.knight.hilt-smash.failed", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1.0F, 0.0F);
            return null;
        } else {
            UtilMessage.message(ent, skill.getClassType().getDisplayName(), "champions.skill.hit-by", Component.text(player.getName(), NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
            effects.addEffect(ent, player, EffectTypes.SLOWNESS, skill.getSlowStrength(), (long) (skill.getDuration(level) * 1000));
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.hit-target", Translations.keyOrText(ent.getName()).color(NamedTextColor.YELLOW), skill.getDisplayName().color(NamedTextColor.GREEN).append(Component.text(" " + level, NamedTextColor.GREEN)));
            damageEventProcessor.processDamageEvent(new DamageEvent(ent, player, null, new SkillDamageCause(skill),
                    skill.getDamage(level), skill.getName()));
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, 1.0F, 1.2F);
            return ent;
        }
    }
}
