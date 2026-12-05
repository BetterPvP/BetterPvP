package me.mykindos.betterpvp.champions.item.augment;

import lombok.AccessLevel;
import lombok.Getter;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableGroup;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.ComponentWrapper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.function.Supplier;

/**
 * One tier of a {@link SkillAugment}, as it sits in a socket. Each (augment, tier) is its own socketable, so items
 * store it by key like any rune, such as {@code champions:multishot_2}.
 * <p>
 * A tier reads its augment's live {@link AugmentState} each time it is asked, so its values, lore and whether it can
 * be socketed follow a reload. One made by {@link SkillAugmentRegistry} reads the registry's state; one made on its
 * own reads the augment's defaults.
 */
@Getter
public final class SkillAugmentTier implements Socketable {

    /** The width augment lore wraps at, as other item lore does. */
    private static final int WRAP_WIDTH = 30;

    private final @NotNull SkillAugment augment;
    private final int tier;
    private final @NotNull NamespacedKey key;
    private final @NotNull List<SocketableGroup> groups;
    @Getter(AccessLevel.NONE)
    private final @NotNull AugmentItemTypes itemTypes;
    @Getter(AccessLevel.NONE)
    private final @NotNull AugmentUsability usability;
    @Getter(AccessLevel.NONE)
    private final @NotNull Supplier<AugmentState> state;

    /**
     * A tier on its own, with its augment's default values, enabled and implemented.
     */
    public SkillAugmentTier(@NotNull SkillAugment augment, int tier, @NotNull AugmentItemTypes itemTypes) {
        this(augment, tier, itemTypes, AugmentUsability.ANYWHERE);
    }

    /**
     * A tier on its own, with its augment's default values, enabled and implemented.
     *
     * @param usability whether the augment could change a skill of an item it fits, for the pedestal's refusal
     */
    public SkillAugmentTier(@NotNull SkillAugment augment, int tier, @NotNull AugmentItemTypes itemTypes,
                            @NotNull AugmentUsability usability) {
        this(augment, tier, itemTypes, usability, constant(AugmentState.defaults(augment)));
    }

    /**
     * @param state the live state of {@code augment}, read every time it is needed
     */
    SkillAugmentTier(@NotNull SkillAugment augment, int tier, @NotNull AugmentItemTypes itemTypes,
                     @NotNull AugmentUsability usability, @NotNull Supplier<AugmentState> state) {
        this.augment = augment;
        this.tier = tier;
        this.key = augment.socketableKey(tier);
        this.groups = groups(augment, itemTypes);
        this.itemTypes = itemTypes;
        this.usability = usability;
        this.state = state;
    }

    private static Supplier<AugmentState> constant(AugmentState state) {
        return () -> state;
    }

    /**
     * @return the live state of this tier's augment: its configured values, reroll weight, and whether it is enabled
     * and implemented
     */
    public @NotNull AugmentState getState() {
        return state.get();
    }

    /**
     * @return the live value {@code key} at this tier, as configured in {@code augments.yml}
     * @throws IllegalArgumentException if the augment doesn't declare {@code key}
     */
    public double value(@NotNull AugmentValueKey key) {
        return getState().value(key, tier);
    }

    /**
     * @return every live value at this tier, in the order they are declared
     */
    public @NotNull List<Double> values() {
        return getState().values(tier);
    }

    /**
     * @return whether the server has this augment switched on; a disabled augment socketed on an item does nothing
     */
    public boolean isEnabled() {
        return getState().enabled();
    }

    /**
     * @return whether what this augment does exists in the game; see {@link AugmentState#implemented()}
     */
    public boolean isImplemented() {
        return getState().implemented();
    }

    /**
     * @return whether players can get this augment; see {@link AugmentState#obtainable()}
     */
    public boolean isObtainable() {
        return getState().obtainable();
    }

    public @NotNull ItemRarity getRarity() {
        return augment.rarity(tier);
    }

    @Override
    public @NotNull String getName() {
        return augment.getName() + (augment.getTiers() > 1 ? " " + SkillAugment.numeral(tier) : "");
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Translations.component("champions.augment.crystal.name", getSocketedName());
    }

    /**
     * Any number of copies of one augment may go on an item. Their effects stack.
     */
    @Override
    public boolean allowsDuplicates() {
        return true;
    }

    /**
     * An item holds at most one behaviour override, even a second copy of the same one (see Override conflicts in
     * {@code docs/SKILL_AUGMENTS.md}). Level and stat augments are never refused here.
     */
    @Override
    public @Nullable Component getSocketRefusal(@NotNull List<Socketable> socketed) {
        final Component unimplemented = unimplementedRefusal();
        if (unimplemented != null) {
            return unimplemented;
        }
        if (!augment.getKind().isOverride()) {
            return null;
        }
        for (Socketable other : socketed) {
            if (other instanceof SkillAugmentTier held && held.getAugment().getKind().isOverride()) {
                return Translations.component("champions.augment.socket.override_conflict",
                        getSocketedName(), held.getSocketedName());
            }
        }
        return null;
    }

    /**
     * A crystal whose behaviour isn't in the game yet goes on no item, so the pedestal refuses it on its own.
     */
    @Override
    public @Nullable Component getStandaloneRefusal() {
        return unimplementedRefusal();
    }

    /**
     * A crystal whose behaviour isn't in the game yet is refused first, whatever the item
     * ({@link #unimplementedRefusal()}). Then an augment that couldn't change any skill the item is used with: a weapon
     * is used with every skill of its weapon type, an armour piece with every passive of its role
     * ({@link AugmentUsability}). Then the one-override rule above applies.
     */
    @Override
    public @Nullable Component getSocketRefusal(@NotNull Item target, @NotNull List<Socketable> socketed) {
        final Component unimplemented = unimplementedRefusal();
        if (unimplemented != null) {
            return unimplemented;
        }
        if (!usableOn(target)) {
            return Translations.component("champions.augment.socket.no_skill", getSocketedName());
        }
        return getSocketRefusal(socketed);
    }

    private boolean usableOn(@NotNull Item target) {
        final SkillType weaponType = itemTypes.weaponType(target);
        if (weaponType != null && augment.acceptsWeapon(weaponType)) {
            return usability.usableOnWeapon(augment, weaponType);
        }
        if (itemTypes.isArmor(target)) {
            final Role role = itemTypes.armorRole(target);
            if (augment.acceptsArmor(role)) {
                return usability.usableOnArmor(augment, role);
            }
        }
        return true;
    }

    /**
     * A crystal whose behaviour isn't in the game yet (a behaviour override with no {@link SkillOverride} bound, see
     * {@link SkillAugmentRegistry}) would do nothing in a socket, so the pedestal refuses it. Staff can still give one.
     *
     * @return why this crystal can't be socketed, or null when its augment is implemented
     */
    @Nullable Component unimplementedRefusal() {
        if (isImplemented()) {
            return null;
        }
        return Translations.component("champions.augment.socket.unimplemented", getSocketedName());
    }

    /**
     * Socketing is permanent: the crystal is used up and nothing can be removed, so the pedestal asks first.
     */
    @Override
    public @NotNull List<Component> getSocketWarning() {
        return Arrays.asList(Translations.rawComponentLines("champions.augment.socket.warning", getSocketedName()));
    }

    /**
     * In a socket an augment is shown by its own name and tier, without the crystal it came as.
     */
    @Override
    public @NotNull Component getSocketedName() {
        Component name = augment.displayName();
        if (augment.getTiers() > 1) {
            name = name.append(Component.text(" " + SkillAugment.numeral(tier)));
        }
        return name;
    }

    /**
     * In a socket an augment takes its tier's rarity colour, which tells it apart from the green runes.
     */
    @Override
    public @NotNull TextColor getSocketColor() {
        return getRarity().getColor();
    }

    @Override
    public @NotNull String getDescription() {
        final StringJoiner joiner = new StringJoiner(", ", getName() + ": ", "");
        joiner.setEmptyValue(getName());
        final List<Double> values = values();
        for (int i = 0; i < values.size(); i++) {
            final AugmentValue value = augment.getValues().get(i);
            joiner.add(value.name() + " " + value.format().signedText(values.get(i)));
        }
        return joiner.toString();
    }

    @Override
    public @NotNull List<Component> getDescriptionLines() {
        return describe(values());
    }

    /**
     * The lore of this tier's Augment Crystal: what it does, which skills it affects and what it does at every tier.
     * The kinds of item it fits are listed under it by the socketable item's own lore.
     */
    @Override
    public @NotNull List<Component> getItemDescriptionLines() {
        final List<Component> lines = new ArrayList<>(getDescriptionLines());

        lines.add(Component.empty());
        lines.add(wrapped(Translations.component("champions.augment.lore.affects",
                augment.targetName().color(NamedTextColor.WHITE))));
        if (!augment.getRequiredTags().isEmpty()) {
            final List<Component> tags = augment.getRequiredTags().stream()
                    .sorted()
                    .map(tag -> Translations.component(tag.getTranslationKey()).color(tag.getColor()))
                    .toList();
            lines.add(wrapped(Translations.component("champions.augment.lore.requires-tags",
                    Component.join(JoinConfiguration.commas(true), tags))));
        }
        for (String requirement : augment.getRequirementKeys()) {
            lines.add(wrapped(Translations.component(requirement)));
        }

        final List<Component> tiers = tierLines();
        if (!tiers.isEmpty()) {
            lines.add(Component.empty());
            lines.add(Translations.component("champions.augment.lore.tiers")
                    .color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            lines.addAll(tiers);
        }
        return lines;
    }

    /**
     * One line per tier with the values that change from tier to tier, this tier's highlighted. Values that are the
     * same at every tier are left out, since the description above already shows them.
     */
    private @NotNull List<Component> tierLines() {
        if (augment.getTiers() <= 1) {
            return List.of();
        }
        final AugmentState live = getState();
        final List<AugmentValue> declared = augment.getValues();
        final List<Integer> changing = new ArrayList<>();
        for (int i = 0; i < declared.size(); i++) {
            final int index = i;
            final double first = live.values(1).get(index);
            for (int other = 2; other <= augment.getTiers(); other++) {
                if (live.values(other).get(index) != first) {
                    changing.add(index);
                    break;
                }
            }
        }
        if (changing.isEmpty()) {
            return List.of();
        }

        final List<Component> lines = new ArrayList<>(augment.getTiers());
        for (int other = 1; other <= augment.getTiers(); other++) {
            final boolean current = other == tier;
            final List<Double> values = live.values(other);
            final List<Component> parts = new ArrayList<>(changing.size());
            for (int index : changing) {
                final AugmentValue value = declared.get(index);
                final String text = value.format().signedText(values.get(index));
                final Component amount = Component.text(text, current ? NamedTextColor.GREEN : NamedTextColor.DARK_GRAY);
                parts.add(Translations.component("champions.augment.lore.tier-value",
                        SkillAugment.valueName(value.name()), amount));
            }
            final TextColor colour = current ? NamedTextColor.WHITE : NamedTextColor.DARK_GRAY;
            lines.add(Component.text(SkillAugment.numeral(other) + " ", colour)
                    .append(Component.join(JoinConfiguration.commas(true), parts).color(colour))
                    .decoration(TextDecoration.ITALIC, false));
        }
        return lines;
    }

    /**
     * The lines of what this tier does, without deferred wrapping, for screens that are not item lore (such as the
     * build menu), which can't wrap them per viewer.
     */
    public @NotNull List<Component> getEffectLines() {
        return Arrays.asList(Translations.componentLines(augment.descriptionKey(), renderedValues(values())));
    }

    private static @NotNull Component wrapped(@NotNull Component line) {
        return ComponentWrapper.markForWrap(line.colorIfAbsent(NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false), WRAP_WIDTH);
    }

    /**
     * Copies of a level or stat augment stack, so their lore shows the total: {@code count} Axe Mastery II give 2 ×
     * {@code count} levels. A behaviour override doesn't stack (one per item), so it keeps its own values.
     */
    @Override
    public @NotNull List<Component> getDescriptionLines(int count) {
        return describe(stackedValues(count));
    }

    /**
     * The values of {@code count} copies of this tier acting together, worked out by the same code that applies them
     * in game: bonus levels by {@link AugmentContext#bonusLevels()}, stat increases and reductions by
     * {@link AugmentStatModifier#stackedValue}. Values that don't stack stay as they are for one copy.
     *
     * @param count how many copies, at least 1
     * @return every value, in the order they are declared
     */
    public @NotNull List<Double> stackedValues(int count) {
        final List<Double> single = values();
        if (count <= 1 || augment.getKind().isOverride()) {
            return single;
        }
        final AugmentContext copies = AugmentContext.of(Collections.nCopies(count, this));
        final List<Double> stacked = new ArrayList<>(single.size());
        for (int i = 0; i < single.size(); i++) {
            final AugmentValueKey key = augment.getValues().get(i).key();
            final Double value = switch (augment.getKind()) {
                case LEVEL -> key.equals(AugmentValueKeys.LEVELS) ? (double) copies.bonusLevels() : null;
                case STAT -> AugmentStatModifier.stackedValue(copies, key);
                default -> null;
            };
            stacked.add(value != null ? value : single.get(i));
        }
        return stacked;
    }

    /**
     * The description for {@code values} as one paragraph, marked to be word-wrapped per viewer. A description is
     * translated as several lines, which are joined here so the wrap runs across the whole text rather than breaking
     * early at the end of each translated line.
     */
    private @NotNull List<Component> describe(List<Double> values) {
        final Component paragraph = ComponentWrapper.joinLines(
                Arrays.asList(Translations.componentLines(augment.descriptionKey(), renderedValues(values))));
        return List.of(ComponentWrapper.markForWrap(paragraph, WRAP_WIDTH));
    }

    private @NotNull ComponentLike[] renderedValues(List<Double> values) {
        final ComponentLike[] args = new ComponentLike[values.size()];
        for (int i = 0; i < values.size(); i++) {
            args[i] = augment.getValues().get(i).render(values.get(i));
        }
        return args;
    }

    @Override
    public @NotNull Collection<@NotNull SocketableGroup> getGroups() {
        return groups;
    }

    @Override
    public String toString() {
        return "SkillAugmentTier[" + key + "]";
    }

    private static List<SocketableGroup> groups(SkillAugment augment, AugmentItemTypes itemTypes) {
        final List<SocketableGroup> groups = new ArrayList<>(2);
        if (augment.slots().contains(AugmentSlot.WEAPON)) {
            groups.add(new SocketableGroup(weaponGroupKey(augment),
                    item -> augment.acceptsWeapon(itemTypes.weaponType(item))));
        }
        if (augment.slots().contains(AugmentSlot.ARMOR)) {
            groups.add(new SocketableGroup(armorGroupKey(augment),
                    item -> itemTypes.isArmor(item) && augment.acceptsArmor(itemTypes.armorRole(item))));
        }
        return List.copyOf(groups);
    }

    private static String weaponGroupKey(SkillAugment augment) {
        final SkillType type = switch (augment.getTarget()) {
            case SWORD -> SkillType.SWORD;
            case AXE -> SkillType.AXE;
            case BOW -> SkillType.BOW;
            case SKILL -> augment.getSkillType();
            default -> null;
        };
        if (type == null) {
            return "champions.augment.group.skill-weapons";
        }
        return switch (type) {
            case SWORD -> "champions.augment.group.swords";
            case AXE -> "champions.augment.group.axes";
            default -> "champions.augment.group.bows";
        };
    }

    private static String armorGroupKey(SkillAugment augment) {
        final Role role = augment.getSkillRole();
        if (augment.getTarget() == AugmentTarget.SKILL && role != null) {
            return "champions.augment.group." + role.name().toLowerCase(Locale.ROOT) + "-armor";
        }
        return "champions.augment.group.armor";
    }
}
