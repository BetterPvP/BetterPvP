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
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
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
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Builds each player's skill chains from their active build and gives them to core's interaction routing
 * (CLANS-226). Registered with core's {@code ActorChainRegistry} by {@code SkillsFeature}.
 * <p>
 * <b>One chain per slot.</b> Sword, axe and bow skills can all start on right click, and a chain allows one root per
 * click, so each slot has its own chain. An input gets the chain of the slot of the item it came from (a sword's
 * right click reaches the sword skill only), plus both passive chains and the global skill's, whatever is held.
 * <p>
 * <b>Stable chains.</b> Running state is keyed by chain id, so each player's chain for a slot is kept (in an
 * {@link ActorChainCache}) for as long as the behaviour in that slot is the same {@link SkillInteractionBinding}. When
 * it changes, the old chain is retired: anything it had running is cancelled. A player's loadout is worked out again
 * after a build or role change, a skill (de)equip, and any change to their held item or armour, which includes a
 * socket change on an item they have on. Slots whose behaviour didn't change keep their chain, so swapping armour
 * doesn't cut a sword channel short. Call {@link #invalidate(Player)} for anything else that changes an override.
 * <p>
 * <b>Background chains.</b> A weapon skill's {@link SkillInteractionBinding#createBackgroundNodes() background roots}
 * (ticks, damage) sit in a second chain for its slot that is offered whatever is held, so they run while the player
 * holds another weapon, as the skill's listeners did. A passive's go in its own chain, which is always offered. They
 * start on inputs that reach every chain (a bow shot among them), so they never take an input from another chain; the
 * one exception is drawing a bow ({@link InteractionInputs#BOW_DRAW}), which only a bow sends.
 * <p>
 * A skill takes part only when a {@link SkillInteraction} is bound for it ({@code @Binds @IntoSet} in its role's
 * module); a skill with none bound gets no chain here.
 */
@Singleton
public class SkillChainProvider implements ActorChainProvider, Listener {

    /** The inputs a background root may start on although they go to one chain: a bow sends them, not a click. */
    private static final Set<InteractionInput> BOW_INPUTS = Set.of(InteractionInputs.BOW_DRAW);

    /** The slots a build holds a skill in. */
    private static final List<SkillType> SLOTS = List.of(SkillType.SWORD, SkillType.AXE, SkillType.BOW,
            SkillType.PASSIVE_A, SkillType.PASSIVE_B, SkillType.GLOBAL);

    private final BuildManager buildManager;
    private final RoleManager roleManager;
    private final Map<Skill, SkillInteractionBinding> bindings;
    private final List<SkillChainOverride> overrides;
    private final Function<@NotNull ItemStack, @Nullable SkillType> slotOf;
    private final ActorChainCache<ChainSlot> chains;

    /** Each player's chains, worked out since their loadout last changed. */
    private final Map<UUID, Loadout> loadouts = new ConcurrentHashMap<>();

    /**
     * Where a chain sits: a slot's own chain, or the background chain of a weapon slot, which holds the roots that run
     * whatever is held.
     */
    private record ChainSlot(@NotNull SkillType slot, boolean background) {
    }

    /**
     * A player's chains: one per weapon slot, offered while its weapon is held, and the chains offered whatever is
     * held (both passives, the global skill, and each weapon skill's background chain).
     */
    private record Loadout(@NotNull Map<SkillType, InteractionChain> weapons, @NotNull List<InteractionChain> always) {

        static final Loadout EMPTY = new Loadout(Map.of(), List.of());

        boolean isEmpty() {
            return weapons.isEmpty() && always.isEmpty();
        }
    }

    /** Players whose loadout changed and whose old chains are still to be retired. */
    private final Set<UUID> stale = ConcurrentHashMap.newKeySet();

    /** Told whenever a player's loadout is invalidated or forgotten. */
    private final List<Consumer<UUID>> invalidationListeners = new CopyOnWriteArrayList<>();

    @Inject
    SkillChainProvider(BuildManager buildManager, RoleManager roleManager, ActiveInteractionTracker tracker,
                       Set<SkillInteraction<?>> bindings, Set<SkillChainOverride> overrides) {
        this(buildManager, roleManager, tracker, bindings, overrides, SkillWeapons::getTypeFrom);
    }

    SkillChainProvider(BuildManager buildManager, RoleManager roleManager, ActiveInteractionTracker tracker,
                       Collection<? extends SkillInteractionBinding> bindings, Set<SkillChainOverride> overrides,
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

        final Loadout loadout = loadout(player);
        if (loadout.isEmpty()) {
            return List.of();
        }

        final SkillType weaponSlot = item == null || item.getType().isAir() ? null : slotOf.apply(item);
        final InteractionChain weaponChain = weaponSlot == null || weaponSlot.isPassive()
                ? null : loadout.weapons().get(weaponSlot);
        if (weaponChain == null) {
            return loadout.always();
        }
        final List<InteractionChain> result = new ArrayList<>(loadout.always().size() + 1);
        result.add(weaponChain);
        result.addAll(loadout.always());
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
        invalidationListeners.forEach(listener -> listener.accept(player.getUniqueId()));
    }

    @Override
    public void forget(@NotNull UUID actorId) {
        loadouts.remove(actorId);
        stale.remove(actorId);
        chains.forget(actorId);
        invalidationListeners.forEach(listener -> listener.accept(actorId));
    }

    /**
     * Tells {@code listener} the id of every player whose loadout is invalidated or forgotten, before their loadout
     * is worked out again. A cache kept per player and skill, such as the resolved augments (CLANS-215), clears on
     * the same triggers this way, without listening for them itself.
     *
     * @param listener called with the player's unique ID
     */
    public void addInvalidationListener(@NotNull Consumer<UUID> listener) {
        invalidationListeners.add(listener);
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

    private @NotNull Loadout loadout(@NotNull Player player) {
        final UUID id = player.getUniqueId();
        final Loadout cached = loadouts.get(id);
        if (cached != null) {
            return cached;
        }

        stale.remove(id);
        final Map<SkillType, InteractionChain> weapons = new EnumMap<>(SkillType.class);
        final List<InteractionChain> passives = new ArrayList<>(2);
        final List<InteractionChain> backgrounds = new ArrayList<>(3);
        for (SkillType slot : SLOTS) {
            final SkillInteractionBinding binding = bindingFor(player, slot);
            if (alwaysOffered(slot)) {
                // A passive's chain is offered whatever is held, so its background roots go in it
                chains.get(id, new ChainSlot(slot, false), binding, () -> build(binding.createNodes(),
                        binding.createBackgroundNodes())).ifPresent(passives::add);
                continue;
            }
            chains.get(id, new ChainSlot(slot, false), binding, () -> build(binding.createNodes(), List.of()))
                    .ifPresent(chain -> weapons.put(slot, chain));
            final List<InteractionChainNode> background = binding == null ? List.of() : binding.createBackgroundNodes();
            chains.get(id, new ChainSlot(slot, true), background.isEmpty() ? null : binding,
                    () -> build(List.of(), background)).ifPresent(backgrounds::add);
        }
        passives.addAll(backgrounds);
        final Loadout loadout = weapons.isEmpty() && passives.isEmpty()
                ? Loadout.EMPTY : new Loadout(weapons, List.copyOf(passives));
        loadouts.put(id, loadout);
        return loadout;
    }

    /**
     * @return whether the slot's chain is offered whatever is held: the passives and the global skill
     */
    private static boolean alwaysOffered(@NotNull SkillType slot) {
        return slot.isPassive() || slot == SkillType.GLOBAL;
    }

    private static @NotNull InteractionChain build(@NotNull List<InteractionChainNode> roots,
                                                   @NotNull List<InteractionChainNode> background) {
        final InteractionChain chain = new InteractionChain();
        roots.forEach(chain::addRoot);
        for (InteractionChainNode node : background) {
            if (!node.getTriggerInput().allowsMultipleRoots() && !BOW_INPUTS.contains(node.getTriggerInput())) {
                throw new IllegalStateException("A background root must start on an input that allows several roots,"
                        + " or on a bow input, not " + node.getTriggerInput().getName());
            }
            chain.addRoot(node);
        }
        return chain;
    }

    /**
     * @return the behaviour of the skill in this slot of the player's build: an override if one applies, else the
     * skill's own; null if the slot is empty or its skill is not on the interaction system
     */
    private @Nullable SkillInteractionBinding bindingFor(@NotNull Player player, @NotNull SkillType slot) {
        final Skill skill = getSkillIn(player, slot);
        if (skill == null) {
            return null;
        }
        final SkillInteractionBinding own = bindings.get(skill);
        if (own == null || slot == SkillType.GLOBAL) {
            return own; // augments don't target global skills
        }
        for (SkillChainOverride override : overrides) {
            final SkillInteractionBinding replacement = override.override(player, skill, slot, own);
            if (replacement != null) {
                return replacement;
            }
        }
        return own;
    }

    /**
     * @return the skill's own behaviour, before any override, or null if it isn't on interactions
     */
    public @Nullable SkillInteractionBinding getOwnBinding(@NotNull Skill skill) {
        return bindings.get(skill);
    }

    /**
     * @return the skill in {@code slot} of the player's active build, such as their axe skill, or null if the slot
     * is empty or they have no role
     */
    public @Nullable Skill getSkillIn(@NotNull Player player, @NotNull SkillType slot) {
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
