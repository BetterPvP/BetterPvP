package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainListener;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.IntSupplier;

/**
 * Works out which augments apply to a player's skill (CLANS-215), for the level modifier (CLANS-216), the stat
 * modifier (CLANS-217) and the override framework (CLANS-219) to read.
 * <p>
 * <b>Where augments are read.</b> An active skill ({@code SWORD}, {@code AXE}, {@code BOW}) reads the crystals of the
 * main-hand item, only while {@link SkillWeapons} says that item is a weapon of the skill's type. A passive reads the
 * crystals of every worn armour piece, added together. Only augments that are enabled and whose
 * {@link SkillAugment#appliesTo predicate} matches the skill are kept, and only while the skill is in the player's
 * active build. Global skills and traits take no augments.
 * <p>
 * <b>Cache.</b> The result is kept per player and skill, and cleared whenever {@link SkillChainProvider} invalidates
 * the player's loadout, which tells this as a {@link SkillChainListener}: a build or role change, a skill (de)equip, and any change to the held item or armour, which
 * includes a socket change on an item the player has on. In the tick a player is invalidated, results are worked out
 * but not kept, because a role change is announced before the new role is stored.
 */
@Singleton
public class AugmentResolver implements SkillChainListener {

    private static final List<EquipmentSlot> ARMOR_SLOTS =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private final Function<@NotNull ItemStack, @Nullable SkillType> weaponType;
    private final Function<@NotNull ItemStack, @NotNull List<Socketable>> sockets;
    private final BiPredicate<Player, Skill> equipped;
    private final IntSupplier currentTick;

    private final Map<UUID, Map<Skill, AugmentContext>> cache = new ConcurrentHashMap<>();
    /** The players invalidated in {@link #settlingTick}, whose results are not kept until the next tick. */
    private final Set<UUID> settling = ConcurrentHashMap.newKeySet();
    private volatile int settlingTick = Integer.MIN_VALUE;

    @Inject
    AugmentResolver(ComponentLookupService components) {
        this(SkillWeapons::getTypeFrom,
                item -> components.getComponent(item, SocketableContainerComponent.class)
                        .map(SocketableContainerComponent::getSocketables)
                        .orElse(List.of()),
                (player, skill) -> skill.getBuildLevel(player) > 0,
                Bukkit::getCurrentTick);
    }

    /**
     * @param weaponType the skill type of a weapon item, null if it is none
     * @param sockets    what is socketed in an item, empty if it has no sockets
     * @param equipped   whether a skill is in the player's active build
     * @param currentTick the server's current tick
     */
    AugmentResolver(Function<@NotNull ItemStack, @Nullable SkillType> weaponType,
                    Function<@NotNull ItemStack, @NotNull List<Socketable>> sockets,
                    BiPredicate<Player, Skill> equipped,
                    IntSupplier currentTick) {
        this.weaponType = weaponType;
        this.sockets = sockets;
        this.equipped = equipped;
        this.currentTick = currentTick;
    }

    /**
     * @param player the player
     * @param skill  one of the player's skills
     * @return the augments that apply to {@code skill} for {@code player} right now, merged per augment and tier;
     * {@link AugmentContext#EMPTY} if none do
     */
    public @NotNull AugmentContext getAugments(@NotNull Player player, @NotNull Skill skill) {
        final UUID id = player.getUniqueId();
        final Map<Skill, AugmentContext> contexts = cache.get(id);
        final AugmentContext cached = contexts == null ? null : contexts.get(skill);
        if (cached != null) {
            return cached;
        }

        final AugmentContext resolved = resolve(player, skill);
        if (settlingTick != currentTick.getAsInt() || !settling.contains(id)) {
            cache.computeIfAbsent(id, key -> new ConcurrentHashMap<>()).put(skill, resolved);
        }
        return resolved;
    }

    /**
     * Forgets everything resolved for a player, so the next lookup reads their items and build again.
     *
     * @param playerId the player's unique ID
     */
    @Override
    public void invalidate(@NotNull UUID playerId) {
        cache.remove(playerId);
        final int tick = currentTick.getAsInt();
        if (tick != settlingTick) {
            settling.clear();
            settlingTick = tick;
        }
        settling.add(playerId);
    }

    private @NotNull AugmentContext resolve(@NotNull Player player, @NotNull Skill skill) {
        final SkillType type = skill.getType();
        if (type == null || type == SkillType.GLOBAL || type == SkillType.TRAIT || !equipped.test(player, skill)) {
            return AugmentContext.EMPTY;
        }

        final PlayerInventory inventory = player.getInventory();
        final List<SkillAugmentTier> applying = new ArrayList<>();
        if (type.isPassive()) {
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                collect(inventory.getItem(slot), skill, applying);
            }
        } else {
            final ItemStack held = inventory.getItemInMainHand();
            if (!held.isEmpty() && weaponType.apply(held) == type) {
                collect(held, skill, applying);
            }
        }
        return AugmentContext.of(applying);
    }

    private void collect(@Nullable ItemStack item, @NotNull Skill skill, @NotNull List<SkillAugmentTier> into) {
        if (item == null || item.isEmpty()) {
            return;
        }
        for (Socketable socketable : sockets.apply(item)) {
            if (socketable instanceof SkillAugmentTier tier && tier.isEnabled()
                    && tier.getAugment().appliesTo(skill)) {
                into.add(tier);
            }
        }
    }
}
