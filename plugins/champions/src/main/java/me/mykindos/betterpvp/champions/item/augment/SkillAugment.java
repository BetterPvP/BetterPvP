package me.mykindos.betterpvp.champions.item.augment;

import com.google.common.base.Preconditions;
import lombok.AccessLevel;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionBinding;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * One augment of the catalogue, such as Swiftness or Multishot, with all its tiers. Each tier is socketed as its own
 * {@link SkillAugmentTier} and comes as its own {@link AugmentCrystalItem}.
 * <p>
 * An augment is a definition and never changes. The id, kind, base rarity, tier count and target are fixed in code
 * because socketed items store a key made from the id and tier. The values and reroll weight declared here are
 * defaults: the live ones come from {@code augments.yml} and are held, with whether the augment is enabled and
 * implemented, in its {@link AugmentState}, which {@link SkillAugmentRegistry} owns.
 */
@Getter
public final class SkillAugment {

    public static final String NAMESPACE = "champions";

    private final @NotNull AugmentId augmentId;
    private final @NotNull String name;
    private final @NotNull AugmentKind kind;
    private final @NotNull ItemRarity baseRarity;
    private final int tiers;
    /**
     * How many tiers the augment had before it was cut down to {@link #tiers}, such as a behaviour override made
     * single-tier. Crystals and sockets saved at one of the dropped tiers load as the top tier.
     */
    private final int formerTiers;
    private final @NotNull AugmentTarget target;
    private final @Nullable Role skillRole;
    /** The skill it targets, by class: each skill is one singleton of its own class. */
    private final @Nullable Class<? extends Skill> skill;
    /** Other skills of the same role and slot it may target instead, such as Overcharge's Deflection. */
    private final @NotNull List<Class<? extends Skill>> alternativeSkills;
    private final @Nullable SkillType skillType;
    private final @NotNull Predicate<IChampionsSkill> requirement;
    /** The tags a skill needs for this augment to affect it, for lore. */
    private final @NotNull Set<SkillTag> requiredTags;
    /** The translation keys of the requirements that are not tags, for lore, such as Echo's. */
    private final @NotNull List<String> requirementKeys;
    private final @NotNull List<AugmentValue> values;
    private final int defaultRerollWeight;
    /** For a behaviour override, which of the skills it applies to it rewrites, given the skill's own behaviour. */
    @Getter(AccessLevel.NONE)
    private final @NotNull BiPredicate<Skill, SkillInteractionBinding> rewrites;
    /** For a behaviour override, its own numbers on a skill it rewrites. */
    private final @NotNull OverrideStats overrideStats;

    private SkillAugment(Builder builder) {
        Preconditions.checkArgument(builder.tiers >= 1, "Augment %s has no tiers", builder.id);
        // Tiers climb to Legendary at most; Mythical is reserved for single-tier augments based there
        Preconditions.checkArgument(builder.baseRarity.ordinal() + builder.tiers - 1 <= ItemRarity.LEGENDARY.ordinal()
                        || (builder.tiers == 1 && builder.baseRarity == ItemRarity.MYTHICAL),
                "Augment %s would reach past Legendary at its top tier", builder.id);
        Preconditions.checkArgument(builder.alternativeSkills.isEmpty() || builder.skill != null,
                "Augment %s names an alternative skill without naming a skill", builder.id);
        Preconditions.checkArgument(builder.formerTiers == 0 || builder.formerTiers > builder.tiers,
                "Augment %s must have had more tiers than it has now", builder.id);
        Preconditions.checkArgument((builder.target == AugmentTarget.SKILL) == (builder.skill != null),
                "Augment %s must name a skill exactly when it targets one", builder.id);
        for (AugmentValue value : builder.values) {
            Preconditions.checkArgument(value.defaults().size() == 1 || value.defaults().size() == builder.tiers,
                    "Value %s of augment %s needs one default or one per tier", value.name(), builder.id);
        }
        Preconditions.checkArgument(builder.values.stream().map(AugmentValue::name).distinct().count()
                == builder.values.size(), "Augment %s has two values with the same name", builder.id);
        Preconditions.checkArgument(builder.kind.isOverride()
                        || (builder.rewrites == null && builder.overrideStats == OverrideStats.NONE),
                "Augment %s says what it rewrites, but is no behaviour override", builder.id);

        this.augmentId = builder.id;
        this.name = builder.name;
        this.kind = builder.kind;
        this.baseRarity = builder.baseRarity;
        this.tiers = builder.tiers;
        this.formerTiers = Math.max(builder.tiers, builder.formerTiers);
        this.target = builder.target;
        this.skillRole = builder.skillRole;
        this.skill = builder.skill;
        this.alternativeSkills = List.copyOf(builder.alternativeSkills);
        this.skillType = builder.skillType;
        this.requirement = builder.requirement;
        this.requiredTags = builder.requiredTags.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(builder.requiredTags));
        this.requirementKeys = List.copyOf(builder.requirementKeys);
        this.values = List.copyOf(builder.values);
        this.defaultRerollWeight = builder.rerollWeight;
        final BiPredicate<Skill, SkillInteractionBinding> declared =
                builder.rewrites == null ? (skill, own) -> true : builder.rewrites;
        // A skill-specific override only ever rewrites the skills it is for
        this.rewrites = target == AugmentTarget.SKILL
                ? (skill, own) -> isTargetSkill(skill) && declared.test(skill, own)
                : declared;
        this.overrideStats = builder.overrideStats;
    }

    /**
     * Starts an augment.
     *
     * @param id         its id, saved on items so it must never change; its overrides bind to the same constant
     * @param name       its English name, for logs
     * @param kind       what it does
     * @param baseRarity the rarity of tier I
     * @param tiers      how many tiers it has
     */
    public static Builder builder(AugmentId id, String name, AugmentKind kind, ItemRarity baseRarity, int tiers) {
        return new Builder(id, name, kind, baseRarity, tiers);
    }

    /**
     * @return the id in kebab case, such as {@code sword-mastery}
     */
    public @NotNull String getId() {
        return augmentId.value();
    }

    /**
     * @return the rarity of {@code tier}: the base rarity moved up one step for each tier above I
     */
    public @NotNull ItemRarity rarity(int tier) {
        checkTier(tier);
        return ItemRarity.values()[baseRarity.ordinal() + tier - 1];
    }

    /**
     * @return the key of the socketable for {@code tier}, such as {@code champions:sword_mastery_2}
     */
    public @NotNull NamespacedKey socketableKey(int tier) {
        checkTier(tier);
        return new NamespacedKey(NAMESPACE, getId().replace('-', '_') + "_" + tier);
    }

    /**
     * @return the key of the Augment Crystal item for {@code tier}, such as {@code champions:sword_mastery_2_crystal}
     */
    public @NotNull NamespacedKey crystalKey(int tier) {
        return new NamespacedKey(NAMESPACE, socketableKey(tier).getKey() + "_crystal");
    }

    /**
     * @param tier a tier as saved on an item or typed in a command, which may be one the augment no longer has
     * @return {@code tier} kept within the tiers the augment has now, so a dropped higher tier reads as the top one
     */
    public int clampTier(int tier) {
        return Math.max(1, Math.min(tiers, tier));
    }

    /**
     * @return the socketable keys of the tiers this augment no longer has, such as {@code champions:multishot_3} for
     * a once three-tier Multishot, each to load as {@link #legacyTier}
     */
    public @NotNull List<NamespacedKey> legacySocketableKeys() {
        final List<NamespacedKey> keys = new ArrayList<>(formerTiers - tiers);
        for (int tier = tiers + 1; tier <= formerTiers; tier++) {
            keys.add(new NamespacedKey(NAMESPACE, getId().replace('-', '_') + "_" + tier));
        }
        return keys;
    }

    /**
     * @return the tier a crystal or socket saved at a dropped tier loads as: the top tier
     */
    public int legacyTier() {
        return tiers;
    }

    /**
     * @return the tier whose path in {@code augments.yml} holds the values of {@code tier}. A cut-down augment's top
     * tier keeps its old top tier's path, so values tuned there carry over.
     */
    int configTier(int tier) {
        return tier == tiers ? formerTiers : tier;
    }

    /**
     * @return the kinds of item this augment can be socketed into
     */
    public @NotNull Set<AugmentSlot> slots() {
        return switch (target) {
            case SWORD, AXE, BOW, ACTIVE -> EnumSet.of(AugmentSlot.WEAPON);
            case PASSIVE -> EnumSet.of(AugmentSlot.ARMOR);
            case ANY -> EnumSet.allOf(AugmentSlot.class);
            case SKILL -> skillType != null && skillType.isPassive()
                    ? EnumSet.of(AugmentSlot.ARMOR)
                    : EnumSet.of(AugmentSlot.WEAPON);
        };
    }

    /**
     * @param weaponType the skill type of a weapon, or null for an item that is no skill weapon
     * @return whether a weapon of that type accepts this augment
     */
    public boolean acceptsWeapon(@Nullable SkillType weaponType) {
        if (weaponType == null || !isWeaponType(weaponType)) {
            return false;
        }
        return switch (target) {
            case SWORD -> weaponType == SkillType.SWORD;
            case AXE -> weaponType == SkillType.AXE;
            case BOW -> weaponType == SkillType.BOW;
            case ACTIVE, ANY -> true;
            case PASSIVE -> false;
            case SKILL -> weaponType == skillType;
        };
    }

    /**
     * @param armorRole the role whose armour a piece is, or null if it is no role's armour
     * @return whether that armour piece accepts this augment
     */
    public boolean acceptsArmor(@Nullable Role armorRole) {
        return switch (target) {
            case PASSIVE, ANY -> true;
            case SKILL -> skillType != null && skillType.isPassive() && armorRole != null && armorRole == skillRole;
            case SWORD, AXE, BOW, ACTIVE -> false;
        };
    }

    /**
     * Whether this augment can affect {@code skill}. It still only affects it for a player who has the skill equipped
     * and the crystal socketed where it counts.
     */
    public boolean appliesTo(@NotNull IChampionsSkill skill) {
        final SkillType type = skill.getType();
        if (type == null || type == SkillType.GLOBAL || type == SkillType.TRAIT) {
            return false;
        }
        final boolean targeted = switch (target) {
            case SWORD -> type == SkillType.SWORD;
            case AXE -> type == SkillType.AXE;
            case BOW -> type == SkillType.BOW;
            case ACTIVE -> isWeaponType(type);
            case PASSIVE -> type.isPassive();
            case ANY -> isWeaponType(type) || type.isPassive();
            case SKILL -> isTargetSkill(skill);
        };
        return targeted && requirement.test(skill);
    }

    /**
     * Whether this behaviour override rewrites {@code skill}, one it {@link #appliesTo applies} to: a skill-specific
     * override only its own skills, and only where the skill's own behaviour is one its override can change, such as
     * a projectile for Multishot.
     *
     * @param own the skill's own behaviour
     */
    public boolean rewrites(@NotNull Skill skill, @NotNull SkillInteractionBinding own) {
        return kind.isOverride() && rewrites.test(skill, own);
    }

    private boolean isTargetSkill(@NotNull IChampionsSkill candidate) {
        if (skill != null && skill.isInstance(candidate)) {
            return true;
        }
        for (Class<? extends Skill> alternative : alternativeSkills) {
            if (alternative.isInstance(candidate)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return whether this augment declares the value {@code key}
     */
    public boolean hasValue(@NotNull AugmentValueKey key) {
        return indexOf(key) >= 0;
    }

    /**
     * @return the default of the value {@code key} at {@code tier}. The live value, as configured, is read from the
     * socketed {@link SkillAugmentTier#value(AugmentValueKey)}.
     * @throws IllegalArgumentException if this augment doesn't declare {@code key}
     */
    public double defaultValue(@NotNull AugmentValueKey key, int tier) {
        checkTier(tier);
        return values.get(valueIndex(key)).defaultAt(tier);
    }

    /**
     * @return the default of every value at {@code tier}, in the order they are declared
     */
    public @NotNull List<Double> defaultValues(int tier) {
        checkTier(tier);
        return values.stream().map(value -> value.defaultAt(tier)).toList();
    }

    /**
     * @return where the value {@code key} is among the declared values
     * @throws IllegalArgumentException if the augment has no such value
     */
    int valueIndex(@NotNull AugmentValueKey key) {
        final int index = indexOf(key);
        Preconditions.checkArgument(index >= 0, "Augment %s has no value %s", getId(), key.name());
        return index;
    }

    private int indexOf(@NotNull AugmentValueKey key) {
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i).key().equals(key)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * @return the translatable name of this augment, without a tier
     */
    public @NotNull Component displayName() {
        return Translations.component("champions.augment." + getId() + ".name");
    }

    /**
     * @return the translatable name of the skills this augment targets: the named skill and its role, or a group of
     * skills such as the equipped sword skill
     */
    public @NotNull Component targetName() {
        if (target == AugmentTarget.SKILL && skillRole != null && skill != null) {
            if (!alternativeSkills.isEmpty()) {
                return Translations.component("champions.augment.target.skill-or", skillNameComponent(skill),
                        skillNameComponent(alternativeSkills.getFirst()), skillRole.getDisplayName());
            }
            return Translations.component("champions.augment.target.skill", skillNameComponent(skill),
                    skillRole.getDisplayName());
        }
        return Translations.component("champions.augment.target." + target.name().toLowerCase(Locale.ROOT));
    }

    private @NotNull Component skillNameComponent(@NotNull Class<? extends Skill> skillClass) {
        return Translations.component(skillNameKey(Objects.requireNonNull(skillRole), skillClass));
    }

    /**
     * The key of a skill's display name, as {@link Skill#getDisplayName()} reads it, worked out from the skill's class
     * because the catalogue has no skill instance: {@code ThreateningShout} of the Brute is
     * {@code champions.skill.brute.threatening-shout.name}. {@code SkillAugmentRegistryTest} checks it against every
     * targeted skill's own key.
     */
    static @NotNull String skillNameKey(@NotNull Role role, @NotNull Class<? extends Skill> skillClass) {
        final String kebab = skillClass.getSimpleName().replaceAll("([a-z0-9])([A-Z])",
                "$1-$2").toLowerCase(Locale.ROOT);
        return "champions.skill." + role.name().toLowerCase(Locale.ROOT) + "." + kebab + ".name";
    }

    /**
     * @return the translatable name of the value named {@code valueName}, such as Cooldown Reduction
     */
    public static @NotNull Component valueName(@NotNull String valueName) {
        return Translations.component("champions.augment.value." + valueName);
    }

    /**
     * @return the base key of this augment's translatable description lines
     */
    public @NotNull String descriptionKey() {
        return "champions.augment." + getId() + ".description";
    }

    @Override
    public String toString() {
        return "SkillAugment[" + getId() + "]";
    }

    private void checkTier(int tier) {
        Preconditions.checkArgument(tier >= 1 && tier <= tiers, "Augment %s has no tier %s", getId(), tier);
    }

    private static boolean isWeaponType(SkillType type) {
        return type == SkillType.SWORD || type == SkillType.AXE || type == SkillType.BOW;
    }

    /**
     * Builds a {@link SkillAugment}.
     */
    public static final class Builder {

        private final AugmentId id;
        private final String name;
        private final AugmentKind kind;
        private final ItemRarity baseRarity;
        private final int tiers;
        private int formerTiers;
        private AugmentTarget target = AugmentTarget.ANY;
        private Role skillRole;
        private Class<? extends Skill> skill;
        private final List<Class<? extends Skill>> alternativeSkills = new ArrayList<>();
        private SkillType skillType;
        private Predicate<IChampionsSkill> requirement = skill -> true;
        private final Set<SkillTag> requiredTags = EnumSet.noneOf(SkillTag.class);
        private final List<String> requirementKeys = new ArrayList<>();
        private final List<AugmentValue> values = new ArrayList<>();
        private int rerollWeight;
        private BiPredicate<Skill, SkillInteractionBinding> rewrites;
        private OverrideStats overrideStats = OverrideStats.NONE;

        private Builder(AugmentId id, String name, AugmentKind kind, ItemRarity baseRarity, int tiers) {
            this.id = id;
            this.name = name;
            this.kind = kind;
            this.baseRarity = baseRarity;
            this.tiers = tiers;
        }

        /** Targets a slot or group of skills. Use {@link #skill} to target one named skill. */
        public Builder target(AugmentTarget target) {
            Preconditions.checkArgument(target != AugmentTarget.SKILL, "Use skill(...) to target one skill");
            this.target = target;
            return this;
        }

        /**
         * Targets one skill, which a weapon of {@code type} or that role's armour uses. A skill's role and type are
         * only known once it is built, so they are named here too; {@code SkillAugmentRegistryTest} checks them
         * against the real skill.
         */
        public Builder skill(Role role, Class<? extends Skill> skill, SkillType type) {
            this.target = AugmentTarget.SKILL;
            this.skillRole = role;
            this.skill = skill;
            this.skillType = type;
            return this;
        }

        /**
         * Also targets {@code skill}, another skill of the role and slot named in {@link #skill}, for an augment that
         * changes whichever of the two the player has equipped (only one of a slot can be).
         */
        public Builder orSkill(Class<? extends Skill> skill) {
            Preconditions.checkState(this.skill != null, "Name the skill with skill(...) first");
            this.alternativeSkills.add(skill);
            return this;
        }

        /** Only affects skills that have {@code tag}. */
        public Builder requires(SkillTag tag) {
            this.requiredTags.add(tag);
            return requires(skill -> skill.hasSkillTag(tag));
        }

        /** Only affects skills that pass {@code requirement}, on top of any earlier requirement. */
        public Builder requires(Predicate<IChampionsSkill> requirement) {
            this.requirement = this.requirement.and(requirement);
            return this;
        }

        /**
         * Only affects skills that pass {@code requirement}, which crystal lore describes with the line at
         * {@code translationKey}.
         */
        public Builder requires(Predicate<IChampionsSkill> requirement, String translationKey) {
            this.requirementKeys.add(translationKey);
            return requires(requirement);
        }

        /**
         * Declares the value {@code key}, which the augment's override reads with the same key.
         *
         * @param perTier the default for each tier, or one default for all of them
         */
        public Builder value(AugmentValueKey key, double... perTier) {
            this.values.add(AugmentValue.of(key, perTier));
            return this;
        }

        /**
         * Marks the augment as cut down from {@code formerTiers} tiers to the tiers it has now. Crystals and sockets
         * saved at a dropped tier then load as the top tier, and the top tier reads its values from the old top
         * tier's path in config.
         */
        public Builder formerTiers(int formerTiers) {
            this.formerTiers = formerTiers;
            return this;
        }

        /**
         * The default reroll weight: how likely the 3-to-1 reroll and identifying an unidentified augment are to give
         * this augment, relative to the others of the same rarity.
         */
        public Builder rerollWeight(int rerollWeight) {
            this.rerollWeight = rerollWeight;
            return this;
        }

        /**
         * For a behaviour override: narrows the skills it applies to down to those whose own behaviour its override
         * can change, such as Multishot to skills that fire projectiles. By default it rewrites every skill it applies
         * to.
         */
        public Builder rewrites(BiPredicate<Skill, SkillInteractionBinding> rewrites) {
            this.rewrites = rewrites;
            return this;
        }

        /** For a behaviour override: its own numbers on a skill it rewrites. */
        public Builder overrideStats(OverrideStats overrideStats) {
            this.overrideStats = overrideStats;
            return this;
        }

        public SkillAugment build() {
            return new SkillAugment(this);
        }
    }

    /**
     * @return {@code tier} as a Roman numeral, such as III
     */
    public static @NotNull String numeral(int tier) {
        return switch (tier) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> Integer.toString(tier);
        };
    }

    /**
     * @return the id of an augment as written in an argument, such as {@code sword-mastery}
     */
    public static @NotNull String normaliseId(@NotNull String argument) {
        return argument.toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
