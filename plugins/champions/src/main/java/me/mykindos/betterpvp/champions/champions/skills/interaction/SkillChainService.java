package me.mykindos.betterpvp.champions.champions.skills.interaction;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.effects.ChampionsEffectTypes;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChain;
import me.mykindos.betterpvp.core.interaction.chain.InteractionChainNode;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import me.mykindos.betterpvp.core.interaction.timing.Timing;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spike (CLANS-225): builds each player's skill chains from their active build, one chain per skill slot, and lets a
 * single player's skill be swapped for another interaction (the augment override path, CLANS-219).
 * <p>
 * Chains are cached and reused while the slot's skill and override are unchanged, because the interaction state
 * manager keys running state by chain id. A new chain for every input would drop a running channel.
 */
@Singleton
public class SkillChainService {

    /** How a ported skill enters the chain: the input that starts it and a factory for its interaction. */
    public record PortedSkill(@NotNull InteractionInput trigger, @NotNull Interaction interaction) {
    }

    /** An override that applies while the player holds an item with this socketable in it. */
    private record SocketOverride(@NotNull NamespacedKey socketable, @NotNull PortedSkill replacement) {
    }

    private record CachedChain(@NotNull String signature, @NotNull InteractionChain chain) {
    }

    private final BuildManager buildManager;
    private final RoleManager roleManager;
    private final EffectManager effectManager;
    private final ComponentLookupService componentLookup;

    private final Map<Skill, PortedSkill> ported = new HashMap<>();
    private final Map<Skill, List<SocketOverride>> socketOverrides = new HashMap<>();
    private final Map<UUID, Map<String, PortedSkill>> overrides = new ConcurrentHashMap<>();
    private final Map<UUID, Map<SkillType, CachedChain>> chains = new ConcurrentHashMap<>();

    @Inject
    SkillChainService(BuildManager buildManager, RoleManager roleManager, EffectManager effectManager,
                      ComponentLookupService componentLookup) {
        this.buildManager = buildManager;
        this.roleManager = roleManager;
        this.effectManager = effectManager;
        this.componentLookup = componentLookup;
    }

    /** Runs this skill as an interaction from now on, and silences its legacy handlers. */
    public void port(@NotNull Skill skill, @NotNull InteractionInput trigger, @NotNull Interaction interaction) {
        ported.put(skill, new PortedSkill(trigger, interaction));
        skill.setInteractionDriven(true);
    }

    /**
     * Replaces how one skill behaves for one player only. Everyone else keeps the ported behaviour. This is all an
     * augment override needs once skills are interactions.
     */
    public void override(@NotNull UUID playerId, @NotNull String skillName,
                         @NotNull InteractionInput trigger, @NotNull Interaction replacement) {
        overrides.computeIfAbsent(playerId, id -> new ConcurrentHashMap<>())
                .put(skillName, new PortedSkill(trigger, replacement));
    }

    /**
     * Replaces how a skill behaves while the player holds a weapon with this socketable in it. This is the augment
     * path: the override comes from the item, so it follows the item and needs no per-player bookkeeping. It is
     * matched by key, because the socketable on a loaded item is core's registry instance.
     */
    public void overrideWhenSocketed(@NotNull NamespacedKey socketable, @NotNull Skill skill,
                                     @NotNull InteractionInput trigger, @NotNull Interaction replacement) {
        socketOverrides.computeIfAbsent(skill, s -> new ArrayList<>())
                .add(new SocketOverride(socketable, new PortedSkill(trigger, replacement)));
    }

    public void clearOverride(@NotNull UUID playerId, @NotNull String skillName) {
        final Map<String, PortedSkill> playerOverrides = overrides.get(playerId);
        if (playerOverrides != null) {
            playerOverrides.remove(skillName);
        }
    }

    /** The chain for the skill in this slot of the player's active build, if that skill is ported. */
    public Optional<InteractionChain> chain(@NotNull Player player, @NotNull SkillType slot) {
        return chain(player, slot, null);
    }

    /** The chain for the skill in this slot, with any override socketed into {@code weapon} applied. */
    public Optional<InteractionChain> chain(@NotNull Player player, @NotNull SkillType slot,
                                            @Nullable ItemStack weapon) {
        final BuildSkill buildSkill = buildSkill(player, slot);
        if (buildSkill == null || !(buildSkill.getSkill() instanceof Skill skill)) {
            return Optional.empty();
        }

        final PortedSkill portedSkill = resolve(player.getUniqueId(), skill, weapon);
        if (portedSkill == null) {
            return Optional.empty();
        }

        final String signature = skill.getName() + "@" + System.identityHashCode(portedSkill.interaction());
        final Map<SkillType, CachedChain> playerChains = chains.computeIfAbsent(player.getUniqueId(),
                id -> new ConcurrentHashMap<>());
        final CachedChain cached = playerChains.get(slot);
        if (cached != null && cached.signature().equals(signature)) {
            return Optional.of(cached.chain());
        }

        final InteractionChain chain = new InteractionChain();
        chain.addRoot(new InteractionChainNode(portedSkill.trigger(), portedSkill.interaction(), Timing.ZERO));
        playerChains.put(slot, new CachedChain(signature, chain));
        return Optional.of(chain);
    }

    /** The chains of the player's two passives that are ported. */
    public List<InteractionChain> passiveChains(@NotNull Player player) {
        final List<InteractionChain> result = new ArrayList<>(2);
        chain(player, SkillType.PASSIVE_A).ifPresent(result::add);
        chain(player, SkillType.PASSIVE_B).ifPresent(result::add);
        return result;
    }

    /**
     * The level the player has this skill at, booster and boost effects included. This is the third copy of this
     * calculation (see {@code Skill.getLevel} and {@code SkillActivationListener.getLevel}); CLANS-209 replaces all
     * three with {@code SkillLevelService}.
     */
    public int level(@NotNull Player player, @NotNull Skill skill) {
        final BuildSkill buildSkill = buildSkill(player, skill.getType());
        if (buildSkill == null || buildSkill.getSkill() != skill) {
            return 0;
        }

        int level = buildSkill.getLevel();
        if (level == 0) {
            return 0;
        }

        final SkillType type = skill.getType();
        if ((type == SkillType.AXE || type == SkillType.SWORD || type == SkillType.BOW)
                && SkillWeapons.isHolding(player, type) && SkillWeapons.hasBooster(player)) {
            level++;
        }

        final EffectType boost = ChampionsEffectTypes.getBoostEffectForSkill(type);
        if (boost != null) {
            final Optional<Effect> effect = effectManager.getEffect(player, boost);
            if (effect.isPresent()) {
                level += effect.get().getAmplifier();
            }
        }
        return level;
    }

    public void forget(@NotNull UUID playerId) {
        chains.remove(playerId);
        overrides.remove(playerId);
    }

    private @Nullable PortedSkill resolve(@NotNull UUID playerId, @NotNull Skill skill, @Nullable ItemStack weapon) {
        final PortedSkill fromSocket = socketOverride(skill, weapon);
        if (fromSocket != null) {
            return fromSocket;
        }
        final Map<String, PortedSkill> playerOverrides = overrides.get(playerId);
        if (playerOverrides != null) {
            final PortedSkill override = playerOverrides.get(skill.getName());
            if (override != null) {
                return override;
            }
        }
        return ported.get(skill);
    }

    private @Nullable PortedSkill socketOverride(@NotNull Skill skill, @Nullable ItemStack weapon) {
        final List<SocketOverride> candidates = socketOverrides.get(skill);
        if (candidates == null || weapon == null || weapon.getType().isAir()) {
            return null;
        }
        final Optional<SocketableContainerComponent> container =
                componentLookup.getComponent(weapon, SocketableContainerComponent.class);
        if (container.isEmpty()) {
            return null;
        }
        for (Socketable socketed : container.get().getSocketables()) {
            for (SocketOverride candidate : candidates) {
                if (candidate.socketable().equals(socketed.getKey())) {
                    return candidate.replacement();
                }
            }
        }
        return null;
    }

    private @Nullable BuildSkill buildSkill(@NotNull Player player, @NotNull SkillType slot) {
        final Role role = roleManager.getRole(player).orElse(null);
        if (role == null) {
            return null;
        }
        final Optional<GamerBuilds> builds = buildManager.getObject(player.getUniqueId().toString());
        if (builds.isEmpty()) {
            return null;
        }
        final RoleBuild build = builds.get().getActiveBuild(role);
        if (build == null) {
            return null;
        }
        final BuildSkill buildSkill = build.getBuildSkill(slot);
        return buildSkill == null || Objects.isNull(buildSkill.getSkill()) ? null : buildSkill;
    }
}
