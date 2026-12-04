package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillDequipEvent;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.scheduler.BPVPTask;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.util.TriState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Kinetics: each arrow or trident the ranger lands stores a charge, up to a cap, and takes away its knockback. Stored
 * charges give the ranger a second jump in the air, which spends them all for a launch that grows with the charge.
 * Charges fade one at a time.
 * <p>
 * The charges are kept in the actor scope (kept through death, as the listener's maps were). Storing one is on damage
 * dealt at {@code NORMAL}, where the listener ran; fading, the second jump's flight and the spin while launched are a
 * background interaction on the tick input, as the listener's updater was.
 * <p>
 * It stays a {@link Listener} for the jump itself, a toggle of flight, which is no input; for a click ending the spin;
 * for death, which ends the launch while the charges stay; and for unequipping the skill, which takes the flight away
 * once the tick no longer reaches the ranger. Only a ranger with charges has their flight touched.
 */
@Singleton
public class KineticsInteraction extends SkillInteraction<Kinetics> implements Listener {

    /** The ranger's stored charges, when they last grew or faded, and whether they are launched. */
    static final ActorKey<Charges> CHARGES = ActorKey.keptOnDeath("kinetics:charges");

    private final ClientManager clients;
    private final EffectManager effects;
    private final TaskScheduler tasks;
    private final ActorStateStore state;
    private final PermanentComponent actionBar;
    private final List<SkillInteraction<Kinetics>> background;

    @Inject
    KineticsInteraction(Kinetics skill, SkillLevelService levels, SkillCosts costs, ClientManager clients,
                        EffectManager effects, TaskScheduler tasks, ActorStateStore state) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.clients = clients;
        this.effects = effects;
        this.tasks = tasks;
        this.state = state;
        this.actionBar = new PermanentComponent(gamer -> {
            final Player player = gamer.getPlayer();
            final Charges charges = player == null ? null : state.get(player.getUniqueId(), CHARGES).orElse(null);
            if (charges == null) {
                return null;
            }
            final int max = skill.getStoredVelocityCount(levels.getEffectiveLevel(player, skill));
            final int stored = Math.min(charges.count, max);
            return Component.text("Kinetic Charge ").color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD)
                    .append(Component.text("■".repeat(stored)).color(NamedTextColor.GREEN))
                    .append(Component.text("■".repeat(Math.max(0, max - stored))).color(NamedTextColor.RED));
        });
        this.background = List.of(new RangerHandler<>(skill, InteractionInputs.TICK, levels, costs,
                (player, level, context) -> tick(player, level, System.currentTimeMillis())));
    }

    @Override
    public @NotNull List<SkillInteraction<Kinetics>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            hit(player, level, event, System.currentTimeMillis());
        }
        return InteractionResult.Success.ADVANCE;
    }

    /** A landed arrow or trident stores a charge and loses its knockback. */
    void hit(@NotNull Player player, int level, @NotNull DamageEvent event, long now) {
        if (!(event.getProjectile() instanceof Arrow) && !(event.getProjectile() instanceof Trident)) {
            return;
        }
        clients.search().online(player).getGamer().getActionBar().add(100, actionBar);
        final Charges charges = state.get(player.getUniqueId(), CHARGES).orElseGet(Charges::new);
        if (charges.count < skill.getStoredVelocityCount(level)) {
            charges.count++;
        }
        charges.lastHit = now;
        state.set(player.getUniqueId(), CHARGES, charges);
        event.setKnockback(false);
    }

    /** Each tick: the second jump's flight, the spin while launched, and a charge fading. */
    void tick(@NotNull Player player, int level, long now) {
        final Charges charges = state.get(player.getUniqueId(), CHARGES).orElse(null);
        if (charges == null) {
            return;
        }
        if (!isFlyer(player)) {
            player.setFlying(false);
        }
        if (!charges.jumped && charges.count > 0) {
            player.setAllowFlight(true);
        }
        if (Footing.isGrounded(player)) {
            charges.jumped = false;
        }
        player.setFlyingFallDamage(TriState.TRUE);

        if (charges.jumped && !Footing.isGrounded(player) && !Footing.isInLiquid(player)
                && !player.getGameMode().isInvulnerable()) {
            // The riptide spin, through NMS
            ((CraftPlayer) player).getHandle().startAutoSpinAttack(1, 0, new ItemStack(Items.TRIDENT));
        }

        if (now - charges.lastHit <= skill.getDamageResetTime(level) * 1000) {
            return;
        }
        if (charges.count > 1) {
            charges.count--;
            charges.lastHit = now;
            return;
        }
        clear(player);
    }

    /** The second jump: spends every charge on a launch along the ranger's look. */
    @EventHandler
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        final Player player = event.getPlayer();
        final Charges charges = state.get(player.getUniqueId(), CHARGES).orElse(null);
        if (charges == null) {
            return;
        }
        if (!isFlyer(player)) {
            player.setAllowFlight(false);
            player.setFlying(false);
        }
        if (charges.count <= 0) {
            return;
        }
        final double multiplier = Math.min(charges.count,
                skill.getStoredVelocityCount(levels.getEffectiveLevel(player, skill)));
        UtilVelocity.velocity(player, null, new VelocityData(player.getLocation().getDirection(), 0.8 + (0.45 * multiplier),
                false, 0.0D, 0.25, 0.25 + (0.1D * multiplier), false), VelocityType.CUSTOM);

        charges.count = 0;
        charges.jumped = true;
        clients.search().online(player).getGamer().getActionBar().remove(actionBar);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_LAND, 2.0f, 1.0f);
        player.setFlyingFallDamage(TriState.TRUE);

        tasks.addTask(new BPVPTask(player.getUniqueId(), uuid -> !Footing.isGrounded(uuid), uuid -> {
            if (Bukkit.getPlayer(uuid) != null) {
                effects.addEffect(player, player, EffectTypes.NO_FALL, skill.getName(), (int) skill.getFallDamageLimit(),
                        250L, true, true, Footing::isGrounded);
            }
        }, 1000));
    }

    /** A click ends the spin. */
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        state.get(event.getPlayer().getUniqueId(), CHARGES).ifPresent(charges -> charges.jumped = false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        state.get(event.getPlayer().getUniqueId(), CHARGES).ifPresent(charges -> charges.jumped = false);
    }

    @EventHandler
    public void onDequip(SkillDequipEvent event) {
        if (event.getBuildSkill().getSkill() == skill) {
            clear(event.getPlayer());
        }
    }

    private void clear(@NotNull Player player) {
        if (state.get(player.getUniqueId(), CHARGES).isEmpty()) {
            return;
        }
        state.remove(player.getUniqueId(), CHARGES);
        clients.search().online(player).getGamer().getActionBar().remove(actionBar);
        if (!isFlyer(player)) {
            player.setAllowFlight(false);
        }
    }

    private static boolean isFlyer(@NotNull Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR;
    }

    /** The ranger's stored charges. */
    static final class Charges {
        int count;
        long lastHit;
        boolean jumped;
    }
}
