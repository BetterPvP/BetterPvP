package me.mykindos.betterpvp.champions.champions.skills.interaction;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.StaticLazer;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BarbedArrows;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.executor.InteractionExecutor;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import me.mykindos.betterpvp.core.item.component.impl.socketables.augments.RecoilAugment;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Spike (CLANS-225): feeds a player's inputs into their skill chains. In the real thing this belongs in core's
 * {@code InteractionListener} behind a per-player chain source (CLANS-226), so skill chains and item chains share one
 * routing path. It is separate here to keep core untouched apart from one executor overload.
 * <p>
 * Ports Leap, Static Lazer and Barbed Arrows on startup, and makes the Recoil Augment override Leap.
 */
@Singleton
public class SkillInteractionListener implements Listener {

    private final SkillChainService chains;
    private final InteractionExecutor executor;
    private final ActiveInteractionTracker tracker;
    private final BarbedArrowsInteraction barbedArrows;

    @Inject
    SkillInteractionListener(SkillChainService chains, InteractionExecutor executor, ActiveInteractionTracker tracker,
                             CooldownManager cooldowns, EnergyService energy, EffectManager effects,
                             Leap leap, StaticLazer staticLazer, BarbedArrows barbedArrows) {
        this.chains = chains;
        this.executor = executor;
        this.tracker = tracker;
        this.barbedArrows = new BarbedArrowsInteraction(barbedArrows, chains, cooldowns, effects);

        chains.port(leap, InteractionInputs.RIGHT_CLICK, new LeapInteraction(leap, chains, cooldowns));
        chains.overrideWhenSocketed(RecoilAugment.KEY, leap, InteractionInputs.RIGHT_CLICK,
                new RecoilLeapInteraction(leap, chains, cooldowns));
        chains.port(staticLazer, InteractionInputs.RIGHT_CLICK,
                new StaticLazerInteraction(staticLazer, chains, cooldowns, energy, effects));
        chains.port(barbedArrows, InteractionInputs.DAMAGE_DEALT, this.barbedArrows);
    }

    /** Right click with a sword, axe or bow routes to the skill in that weapon's slot. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (BlockKinds.usable(event.getClickedBlock())) {
            return;
        }

        final Player player = event.getPlayer();
        final ItemStack mainHand = player.getInventory().getItemInMainHand();
        final SkillType slot = SkillWeapons.getTypeFrom(mainHand);
        if (slot == null || slot.isPassive()) {
            return;
        }

        chains.chain(player, slot, mainHand).ifPresent(chain -> route(player, chain, mainHand));
    }

    /**
     * Passive damage triggers. NORMAL matches the legacy skill handlers, but MONITOR (as core's
     * {@code InteractionListener} uses) would also work: modifiers are only resolved after the event, in the finalizer.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamageDealt(DamageEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        for (InteractionChain chain : chains.passiveChains(player)) {
            executor.processInput(player, InteractionInputs.DAMAGE_DEALT, chain, null, null,
                    tracker.getActiveInteractions(), context -> {
                        context.set(InputMeta.DAMAGE_EVENT, event);
                        context.set(InputMeta.DAMAGER, player);
                        if (event.isDamageeLiving()) {
                            context.set(InputMeta.TARGET, event.getLivingDamagee());
                        }
                    });
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        chains.forget(event.getPlayer().getUniqueId());
        barbedArrows.forget(event.getPlayer().getUniqueId());
    }

    private void route(Player player, InteractionChain chain, ItemStack mainHand) {
        executor.processInput(player, InteractionInputs.RIGHT_CLICK, chain, null, mainHand,
                tracker.getActiveInteractions(), null);
    }
}
