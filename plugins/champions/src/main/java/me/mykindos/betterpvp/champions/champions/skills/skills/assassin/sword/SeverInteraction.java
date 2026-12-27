package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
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
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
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

import java.time.Duration;

/**
 * Sever, on right click with a sword: the enemy clicked bleeds, if they are close enough; clicking nothing, someone
 * out of reach, a friend or someone in creative wastes it.
 * <p>
 * The listener skill was not an interact skill: it heard right clicks itself and fired its own use event, which is now
 * the use event every active skill on interactions fires. Its click rules (no off hand, no usable blocks, not right
 * after opening a door) are the adapter's. The bleed and the reach go through the stat lookup (duration and range).
 * <p>
 * <b>Why this is still a listener.</b> Core has no input for right clicking an entity, which is how Sever hits.
 * {@link #onEntityInteract} hears it, as the skill did, and sends it to the assassin's sword chain as a right click with
 * the entity as its target; the plain right click the client sends after it is then skipped, as the skill skipped it.
 * As before, it cancels every right click on a living entity, whoever makes it.
 */
@Singleton
public class SeverInteraction extends SkillInteraction<Sever> implements Listener {

    /** Set when an entity right click was just sent on, so the plain click that follows it is not a second use. */
    static final ActorKey<Boolean> ENTITY_CLICK = ActorKey.of("sever:entity-click");

    private final EffectManager effects;
    private final ActorStateStore state;
    private final InteractionExecutor executor;
    private final ActiveInteractionTracker tracker;
    private final Provider<SkillChainProvider> chains;

    @Inject
    SeverInteraction(Sever skill, SkillLevelService levels, SkillCosts costs, EffectManager effects,
                     ActorStateStore state, InteractionExecutor executor, ActiveInteractionTracker tracker,
                     Provider<SkillChainProvider> chains) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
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
        sever(player, level, context.getOrNull(InputMeta.TARGET));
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

    void sever(Player player, int level, @Nullable LivingEntity ent) {
        if (ent == null) {
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SPIDER_HURT, 1.0F, 0.5F);
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.failed", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            return;
        }

        boolean withinRange = UtilMath.offset(player, ent) <= skill.stat(player, SkillStat.RANGE, skill.getHitDistance());
        if (UtilPlayer.isCreativeOrSpectator(ent) || UtilEntity.getRelation(player, ent) == EntityProperty.FRIENDLY || !withinRange) {
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.failed", skill.getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SPIDER_HURT, 1.0F, 0.5F);
        } else {
            effects.addEffect(ent, player, EffectTypes.BLEED, 1, (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L));
            UtilMessage.message(player, skill.getClassType().getDisplayName(), "champions.skill.assassin.sever.severed", Translations.keyOrText(ent.getName()).color(NamedTextColor.GREEN));
            UtilMessage.message(ent, skill.getClassType().getDisplayName(), "champions.skill.assassin.sever.severed-by", Component.text(player.getName(), NamedTextColor.GREEN));
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SPIDER_HURT, 1.0F, 1.5F);
        }
    }
}
