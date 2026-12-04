package me.mykindos.betterpvp.champions.champions.skills.interaction;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.builds.event.ChampionsBuildLoadedEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.ApplyBuildEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillDequipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillEquipEvent;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeEvent;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.source.ActorChainCache;
import me.mykindos.betterpvp.core.interaction.source.ActorChainProvider;
import me.mykindos.betterpvp.core.interaction.tracker.ActiveInteractionTracker;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Builds each player's skill chains from their active build and gives them to core's interaction routing
 * (CLANS-226). Registered with core's {@code ActorChainRegistry} by {@code SkillsFeature}.
 * <p>
 * <b>One chain per slot.</b> Sword, axe and bow skills can all start on right click, and a chain allows one root per
 * click, so each slot has its own chain. An input gets the chain of the slot of the item it came from (a sword's
 * right click reaches the sword skill only), plus both passive chains, whatever is held.
 * <p>
 * <b>Stable chains.</b> Running state is keyed by chain id, so each player's chain for a slot is kept (in an
 * {@link ActorChainCache}) for as long as the behaviour in that slot is the same {@link SkillInteractionBinding}. When
 * it changes, the old chain is retired: anything it had running is cancelled. A player's loadout is worked out again
 * after a build or role change, a skill (de)equip, and any change to their held item or armour, which includes a
 * socket change on an item they have on. Slots whose behaviour didn't change keep their chain, so swapping armour
 * doesn't cut a sword channel short. Call {@link #invalidate(Player)} for anything else that changes an override.
 * <p>
 * A skill takes part only when a {@link SkillInteractionBinding} is bound for it. Until a role is ported (CLANS-227)
 * none is, and this provider returns no chains at all.
 */
@Singleton
public class SkillChainProvider implements ActorChainProvider, Listener {

    /** The slots a build holds a skill in. */
    private static final List<SkillType> SLOTS = List.of(SkillType.SWORD, SkillType.AXE, SkillType.BOW,
            SkillType.PASSIVE_A, SkillType.PASSIVE_B);

    private final BuildManager buildManager;
    private final RoleManager roleManager;
    private final Map<Skill, SkillInteractionBinding> bindings;
    private final List<SkillChainOverride> overrides;
    private final Function<@NotNull ItemStack, @Nullable SkillType> slotOf;
    private final ActorChainCache<SkillType> chains;

    /** Each player's chain per slot, worked out since their loadout last changed. */
    private final Map<UUID, Map<SkillType, InteractionChain>> loadouts = new ConcurrentHashMap<>();

    /** Players whose loadout changed and whose old chains are still to be retired. */
    private final Set<UUID> stale = ConcurrentHashMap.newKeySet();

    @Inject
    SkillChainProvider(BuildManager buildManager, RoleManager roleManager, ActiveInteractionTracker tracker,
                       Set<SkillInteractionBinding> bindings, Set<SkillChainOverride> overrides) {
        this(buildManager, roleManager, tracker, bindings, overrides, SkillWeapons::getTypeFrom);
    }

    SkillChainProvider(BuildManager buildManager, RoleManager roleManager, ActiveInteractionTracker tracker,
                       Set<SkillInteractionBinding> bindings, Set<SkillChainOverride> overrides,
                       Function<@NotNull ItemStack, @Nullable SkillType> slotOf) {
        this.buildManager = buildManager;
        this.roleManager = roleManager;
        this.overrides = List.copyOf(overrides);
        this.slotOf = slotOf;
        this.chains = new ActorChainCache<>(tracker);
        final Map<Skill, SkillInteractionBinding> bySkill = new HashMap<>();
        for (SkillInteractionBinding binding : bindings) {
            final SkillInteractionBinding previous = bySkill.put(binding.getSkill(), binding);
            if (previous != null) {
                throw new IllegalStateException("Two interactions are bound for " + binding.getSkill().getName());
            }
        }
        this.bindings = Map.copyOf(bySkill);
    }

    @Override
    public @NotNull List<InteractionChain> getChains(@NotNull LivingEntity actor, @Nullable ItemStack item) {
        if (bindings.isEmpty() || !(actor instanceof Player player)) {
            return List.of();
        }

        final Map<SkillType, InteractionChain> loadout = loadout(player);
        if (loadout.isEmpty()) {
            return List.of();
        }

        final List<InteractionChain> result = new ArrayList<>(3);
        final SkillType weaponSlot = item == null || item.getType().isAir() ? null : slotOf.apply(item);
        if (weaponSlot != null && !weaponSlot.isPassive()) {
            final InteractionChain weaponChain = loadout.get(weaponSlot);
            if (weaponChain != null) {
                result.add(weaponChain);
            }
        }
        final InteractionChain passiveA = loadout.get(SkillType.PASSIVE_A);
        if (passiveA != null) {
            result.add(passiveA);
        }
        final InteractionChain passiveB = loadout.get(SkillType.PASSIVE_B);
        if (passiveB != null) {
            result.add(passiveB);
        }
        return result;
    }

    /**
     * Work the player's loadout out again on their next input, or next tick at the latest. Chains whose behaviour
     * changed are replaced and anything they had running is cancelled.
     *
     * @param player the player
     */
    public void invalidate(@NotNull Player player) {
        loadouts.remove(player.getUniqueId());
        stale.add(player.getUniqueId());
    }

    @Override
    public void forget(@NotNull UUID actorId) {
        loadouts.remove(actorId);
        stale.remove(actorId);
        chains.forget(actorId);
    }

    /**
     * Retires the chains of players whose loadout changed and who sent no input since, so a channel whose skill was
     * swapped out doesn't run on until their next click.
     */
    @UpdateEvent
    public void retireStaleChains() {
        if (stale.isEmpty()) {
            return;
        }
        for (UUID id : List.copyOf(stale)) {
            final Player player = Bukkit.getPlayer(id);
            if (player == null) {
                forget(id);
            } else {
                loadout(player);
            }
        }
    }

    // MARK: What changes a loadout

    @EventHandler(priority = EventPriority.MONITOR)
    public void onApplyBuild(ApplyBuildEvent event) {
        invalidate(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoadBuilds(ChampionsBuildLoadedEvent event) {
        invalidate(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSkillEquip(SkillEquipEvent event) {
        invalidate(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSkillDequip(SkillDequipEvent event) {
        invalidate(event.getPlayer());
    }

    /**
     * Fires before the role is stored, so the loadout is only marked stale here and worked out on the next input or
     * tick, when the new role is in place.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRoleChange(RoleChangeEvent event) {
        if (event.getLivingEntity() instanceof Player player) {
            invalidate(player);
        }
    }

    /**
     * The held item or a piece of armour changed: a different weapon, armour on or off, or a socket change on an item
     * the player has on. Any of these can change an override.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEquipmentChange(EntityEquipmentChangedEvent event) {
        if (event.getEntity() instanceof Player player) {
            invalidate(player);
        }
    }

    // MARK: Building

    private @NotNull Map<SkillType, InteractionChain> loadout(@NotNull Player player) {
        final UUID id = player.getUniqueId();
        final Map<SkillType, InteractionChain> cached = loadouts.get(id);
        if (cached != null) {
            return cached;
        }

        stale.remove(id);
        final Map<SkillType, InteractionChain> loadout = new EnumMap<>(SkillType.class);
        for (SkillType slot : SLOTS) {
            final SkillInteractionBinding binding = bindingFor(player, slot);
            chains.get(id, slot, binding, () -> {
                final InteractionChain chain = new InteractionChain();
                chain.addRoot(binding.createNode());
                return chain;
            }).ifPresent(chain -> loadout.put(slot, chain));
        }
        loadouts.put(id, loadout);
        return loadout;
    }

    /**
     * @return the behaviour of the skill in this slot of the player's build: an override if one applies, else the
     * skill's own; null if the slot is empty or its skill is not on the interaction system
     */
    private @Nullable SkillInteractionBinding bindingFor(@NotNull Player player, @NotNull SkillType slot) {
        final Skill skill = skillIn(player, slot);
        if (skill == null) {
            return null;
        }
        final SkillInteractionBinding own = bindings.get(skill);
        if (own == null) {
            // Not ported: its legacy handlers still run it, so an override here would run alongside them
            return null;
        }
        for (SkillChainOverride override : overrides) {
            final SkillInteractionBinding replacement = override.override(player, skill, slot);
            if (replacement != null) {
                return replacement;
            }
        }
        return own;
    }

    private @Nullable Skill skillIn(@NotNull Player player, @NotNull SkillType slot) {
        final Role role = roleManager.getRole(player).orElse(null);
        if (role == null) {
            return null;
        }
        final GamerBuilds builds = buildManager.getObject(player.getUniqueId().toString()).orElse(null);
        if (builds == null) {
            return null;
        }
        final RoleBuild build = builds.getActiveBuild(role);
        if (build == null) {
            return null;
        }
        final BuildSkill buildSkill = build.getBuildSkill(slot);
        if (buildSkill == null || buildSkill.getLevel() <= 0) {
            return null;
        }
        return buildSkill.getSkill();
    }
}
