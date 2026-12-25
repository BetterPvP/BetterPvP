package me.mykindos.betterpvp.champions.champions.skills;

import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildSkill;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillUpdateEvent;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModifier;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargedSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.IntToDoubleFunction;


@Singleton
@CustomLog
public abstract class Skill implements IChampionsSkill {

    protected final Champions champions;
    protected final ChampionsManager championsManager;

    private boolean enabled;
    private int maxLevel;
    protected double cooldown;
    protected double cooldownDecreasePerLevel;
    protected int energy;
    protected double energyDecreasePerLevel;
    protected double energyStartCost;
    protected double energyStartCostDecreasePerLevel;
    protected double baseCharge;
    protected double chargeIncreasePerLevel;

    private boolean canUseWhileSlowed;

    private boolean canUseWhileStunned;

    private boolean canUseWhileSilenced;

    private boolean canUseWhileLevitating;

    private boolean canUseInLiquid;

    private volatile Set<SkillTag> skillTags;

    public Skill(Champions champions, ChampionsManager championsManager) {
        this.champions = champions;
        this.championsManager = championsManager;
        loadConfig();
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean canUseWhileSlowed() {
        return canUseWhileSlowed;
    }

    @Override
    public boolean canUseWhileStunned() {
        return canUseWhileStunned;
    }

    @Override
    public boolean canUseWhileSilenced() {
        return canUseWhileSilenced;
    }

    @Override
    public boolean canUseWhileLevitating() {
        return canUseWhileLevitating;
    }

    @Override
    public boolean canUseInLiquid() {
        return canUseInLiquid;
    }

    // Description rendering now provided directly by each skill via Component[] getDescription(int level)

    /**
     * What this skill is about, as named by its {@link SkillTags} annotation. Augments use them to decide which
     * skills they apply to. How the skill is used (charged, channelled, toggled) is its skill type, not a tag.
     *
     * @return this skill's tags, which never change
     */
    @Override
    public Set<SkillTag> getSkillTags() {
        Set<SkillTag> tags = skillTags;
        if (tags == null) {
            final EnumSet<SkillTag> named = EnumSet.noneOf(SkillTag.class);
            final SkillTags annotation = getClass().getAnnotation(SkillTags.class);
            if (annotation != null) {
                named.addAll(List.of(annotation.value()));
            }
            tags = Collections.unmodifiableSet(named);
            skillTags = tags;
        }
        return tags;
    }

    /**
     * The lore line under the skill's name: how it is used, from its skill type, then its {@link #getSkillTags() tags}.
     */
    @Override
    public Component getTags() {
        Component component = Component.empty();
        if (this instanceof ChargedSkill) {
            component = component.append(tagComponent("charge", NamedTextColor.AQUA));
        }
        if (this instanceof PreparedArrowSkill) {
            component = component.append(tagComponent("arrow", NamedTextColor.DARK_BLUE));
        }
        if (this instanceof EnergyChannelSkill || this instanceof EnergySkill) {
            component = component.append(tagComponent("energy", NamedTextColor.YELLOW));
        }
        if (this instanceof ToggledSkill) {
            component = component.append(tagComponent("toggle", NamedTextColor.GRAY));
        }
        if (this instanceof ChannelledSkill && !(this instanceof ChargedSkill)) {
            component = component.append(tagComponent("channel", NamedTextColor.BLUE));
        }
        for (SkillTag tag : getSkillTags()) {
            component = component.append(Translations.component(tag.getTranslationKey()).color(tag.getColor()).appendSpace());
        }

        if (component.equals(Component.empty())) {
            return null;
        }

        return component;
    }

    private Component tagComponent(String tag, NamedTextColor color) {
        return Translations.component("champions.skill.tag." + tag)
                .color(color)
                .appendSpace();
    }

    /**
     * The player-facing, translatable display name of this skill. This is resolved per-viewer at render
     * time from {@code champions.skill.<role>.<skill>.name} (mirroring the description key scheme), where
     * {@code <role>} is the class type (or {@code global} for class-less skills) and {@code <skill>} is the
     * kebab-cased {@link #getName()}. {@link #getName()} itself remains the stable internal identifier and
     * must not be used for display.
     *
     * @return the translatable display name component
     */
    public Component getDisplayName() {
        return Translations.component(translationKey("name"));
    }

    /** What the skill does in one short sentence without numbers, for the menu a skill is picked from. */
    public Component getSummary() {
        return Translations.component(translationKey("summary"));
    }

    private String translationKey(String part) {
        final String classPart = getClassType() != null ? getClassType().name().toLowerCase() : "global";
        final String skillPart = getName().toLowerCase().replace(" ", "-");
        return "champions.skill." + classPart + "." + skillPart + "." + part;
    }

    /**
     * The item model this skill is drawn with in menus, derived from {@link #getName()} so that no skill
     * needs an override: {@code "Excessive Force"} resolves to
     * {@code betterpvp:menu/gui/classes/skills/excessive_force}. The resource pack carries a model for
     * every skill, with unmatched ones pointing at the blank skill slot.
     *
     * @return the item model key for this skill's icon
     */
    public Key getIcon() {
        final String iconName = getName().toLowerCase()
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        return Key.key("betterpvp", "menu/gui/classes/skills/" + iconName);
    }

    /**
     * How long the player still waits for this skill, from 0 for ready to 1, when it keeps charges of its own and the
     * cooldown under its name doesn't say. That cooldown only times the next charge.
     */
    public OptionalDouble getChargeWait(Player player) {
        return OptionalDouble.empty();
    }

    @Override
    public int getMaxLevel() {
        return maxLevel;
    }

    public void reload() {
        try {
            loadConfig();
        } catch (Exception ex) {
            log.error("Something went wrong loading the skill configuration for {}", getName(), ex).submit();
        }
    }

    protected String getPath(String name) {
        String path;
        if (getClassType() != null) {
            path = "skills." + getClassType().name().toLowerCase() + "." + getName().toLowerCase().replace(" ", "") + "." + name;
        } else {
            path = "skills.global." + getName().toLowerCase().replace(" ", "") + "." + name;
        }
        return path;
    }

    protected <T> T getConfig(String name, T defaultValue, Class<T> type) {
        return champions.getConfig("skills/skills").getOrSaveObject(getPath(name), defaultValue, type);
    }

    /**
     * @param name         name of the value
     * @param defaultValue default value
     * @param type         The type of default value
     * @param <T>          The type of default value
     * @return returns the config value if exists, or the default value if it does not. Does not save value in the config
     */
    protected <T> T getConfigObject(String name, T defaultValue, Class<T> type) {
        return champions.getConfig("skills/skills").getObject(getPath(name), type, defaultValue);
    }


    @Override
    public final void loadConfig() {
        enabled = getConfig("enabled", true, Boolean.class);
        maxLevel = getConfig("maxlevel", 5, Number.class).intValue();

        if (this instanceof CooldownSkill) {
            cooldown = getConfig("cooldown", 1.0, Number.class).doubleValue();
            cooldownDecreasePerLevel = getConfig("cooldownDecreasePerLevel", 1.0, Number.class).doubleValue();
        }

        if (this instanceof EnergySkill || this instanceof EnergyChannelSkill) {
            energy = getConfig("energy", 0, Number.class).intValue();
            energyDecreasePerLevel = getConfig("energyDecreasePerLevel", 1.0, Number.class).doubleValue();
        }

        if (this instanceof ActiveToggledSkill) {
            energyStartCost = getConfig("energyStartCost", 10.0, Number.class).doubleValue();
            energyStartCostDecreasePerLevel = getConfig("energyStartCostDecreasePerLevel", 0.0, Number.class).doubleValue();
        }

        if (this instanceof ChargedSkill) {
            baseCharge = getConfig("baseCharge", 0.40, Number.class).doubleValue();
            chargeIncreasePerLevel = getConfig("chargeIncreasePerLevel", 0.10, Number.class).doubleValue();
        }

        canUseWhileSlowed = getConfigObject("canUseWhileSlowed", true, Boolean.class);
        canUseWhileSilenced = getConfigObject("canUseWhileSilenced", false, Boolean.class);
        canUseWhileStunned = getConfigObject("canUseWhileStunned", false, Boolean.class);
        canUseWhileLevitating = getConfigObject("canUseWhileLevitating", false, Boolean.class);
        canUseInLiquid = getConfigObject("canUseInLiquid", false, Boolean.class);

        loadSkillConfig();
    }

    /**
     * @param method a method that takes the level
     * @param level  the level of the skill
     * @return A mini-message formatted string with the value to 2 decimal places
     */
    public String getValueString(IntToDoubleFunction method, int level) {
        return getValueString(method, level, 1);
    }

    public String getValueString(IntToDoubleFunction method, int level, int decimalPlaces) {
        return getValueString(method, level, 1, "", decimalPlaces);
    }

    /**
     * @param method        a method that takes the level
     * @param level         the level of the skill
     * @param multiplier    the multiplier to multiply the value by
     * @param decimalPlaces number of decimal places to use
     * @return A mini-message formatted string with the value
     */
    public String getValueString(IntToDoubleFunction method, int level, double multiplier, String suffix, int decimalPlaces) {
        double currentValue = method.applyAsDouble(level) * multiplier;
        double nextValue = method.applyAsDouble(level + 1) * multiplier;
        //if level is the same, it's a static value
        if (currentValue == nextValue) {
            return "<yellow>" + UtilFormat.formatNumber(currentValue, decimalPlaces, true) + "</yellow>" + suffix;
        }

        //it is a varying value, needs to be green
        String valueString = "<green>" + UtilFormat.formatNumber(currentValue, decimalPlaces, true) + "</green>" + suffix;

        if (level < getMaxLevel()) {
            double difference = nextValue - currentValue;
            if (difference > 0) {
                return valueString + " (+<green>" + UtilFormat.formatNumber(difference, decimalPlaces, true) + "</green>)";
            } else {
                difference = Math.abs(difference);
                return valueString + " (-<green>" + UtilFormat.formatNumber(difference, decimalPlaces, true) + "</green>)";
            }
        }
        return valueString;
    }

    /**
     * Returns a styled value {@link Component} for a level-dependent skill value.
     * Mirrors {@link #getValueString} colouring: values that change between this
     * level and the next render green, static values render yellow. Varying values
     * are also followed by the gain the next level would bring, e.g. {@code 5.0 (+1.0)}.
     *
     * @param method a method that takes the level
     * @param level  the level of the skill
     * @return a coloured component holding the formatted value
     */
    public Component getValueComponent(IntToDoubleFunction method, int level) {
        return getValueComponent(method, level, 1, 1);
    }

    /**
     * @param method        a method that takes the level
     * @param level         the level of the skill
     * @param decimalPlaces number of decimal places to use
     * @return a coloured component holding the formatted value
     */
    public Component getValueComponent(IntToDoubleFunction method, int level, int decimalPlaces) {
        return getValueComponent(method, level, 1, decimalPlaces);
    }

    /**
     * @param method        a method that takes the level
     * @param level         the level of the skill
     * @param multiplier    the multiplier to multiply the value by
     * @param decimalPlaces number of decimal places to use
     * @return a coloured component holding the formatted value
     */
    public Component getValueComponent(IntToDoubleFunction method, int level, double multiplier, int decimalPlaces) {
        return getValueComponent(method, level, multiplier, decimalPlaces, "");
    }

    /**
     * As {@link #getValueComponent(IntToDoubleFunction, int, double, int)} but appends a literal
     * suffix (e.g. {@code "%"}) to the formatted value, keeping it the same colour as the value.
     *
     * @param method        a method that takes the level
     * @param level         the level of the skill
     * @param multiplier    the multiplier to multiply the value by
     * @param decimalPlaces number of decimal places to use
     * @param suffix        literal text appended after the value
     * @return a coloured component holding the formatted value and suffix
     */
    public Component getValueComponent(IntToDoubleFunction method, int level, double multiplier, int decimalPlaces, String suffix) {
        double currentValue = method.applyAsDouble(level) * multiplier;
        double nextValue = method.applyAsDouble(level + 1) * multiplier;

        // if the value is the same next level it is static (yellow) and has no gain to preview
        if (currentValue == nextValue) {
            return Component.text(UtilFormat.formatNumber(currentValue, decimalPlaces, true) + suffix, NamedTextColor.YELLOW);
        }

        // it is a varying value, needs to be green
        final Component value = Component.text(UtilFormat.formatNumber(currentValue, decimalPlaces, true) + suffix, NamedTextColor.GREEN);
        if (level >= getMaxLevel()) {
            return value;
        }

        // show what putting another point into this skill would do, e.g. "5.0 (+1.0)"
        final double difference = nextValue - currentValue;
        final String sign = difference > 0 ? "+" : "-";
        return value.append(Component.text(" (", NamedTextColor.GRAY))
                .append(Component.text(sign + UtilFormat.formatNumber(Math.abs(difference), decimalPlaces, true), NamedTextColor.GREEN))
                .append(Component.text(")", NamedTextColor.GRAY));
    }

    /**
     * Called when a player, for any reason, equips this skill.
     * i.e: Logging in, changing classes, editing build.
     *
     * @param player The player that equipped the skill
     * @param gamer
     */
    public void trackPlayer(Player player, Gamer gamer) {
    }

    /**
     * Called when a player, for any reason, unequips this skill.
     * i.e: Logging out, changing classes, editing build.
     *
     * @param player The player that unequipped the skill
     * @param gamer
     */
    public void invalidatePlayer(Player player, Gamer gamer) {
    }

    /**
     * Called when a skill is updated via {@link SkillUpdateEvent event}
     * @param player
     * @param gamer
     */
    public void updatePlayer(Player player, Gamer gamer) {

    }

    public void loadSkillConfig() {
    }

    public boolean hasSkill(Player player) {
        Optional<GamerBuilds> gamerBuildsOptional = championsManager.getBuilds().getObject(player.getUniqueId().toString());
        return gamerBuildsOptional.filter(this::hasSkill).isPresent();
    }

    /**
     * Check if a gamer has the current skill equipped
     *
     * @param builds The gamers builds
     * @return True if their
     */
    protected boolean hasSkill(GamerBuilds builds) {
        return getSkill(builds).isPresent();
    }

    protected Optional<BuildSkill> getSkill(Player player) {
        Optional<GamerBuilds> gamerBuildOptional = championsManager.getBuilds().getObject(player.getUniqueId().toString());
        if (gamerBuildOptional.isPresent()) {
            return getSkill(gamerBuildOptional.get());
        }
        return Optional.empty();
    }

    protected Optional<BuildSkill> getSkill(GamerBuilds gamerBuilds) {
        final Player player = Objects.requireNonNull(gamerBuilds.getClient().getGamer().getPlayer());
        Role role = championsManager.getRoles().getRole(player).orElse(null);
        if (role == null) {
            return Optional.empty(); // No kit equipped, so there is no build to read
        }

        if (role == getClassType() || getClassType() == null) {
            RoleBuild roleBuild = gamerBuilds.getActiveBuild(role);
            if (roleBuild == null) {
                return Optional.empty();
            }
            BuildSkill buildSkill = roleBuild.getBuildSkill(getType());
            if (buildSkill != null && buildSkill.getSkill() != null) {
                if (buildSkill.getSkill().equals(this)) {
                    return Optional.of(buildSkill);
                }
            }
        }

        return Optional.empty();
    }

    /**
     * @return the level of this skill for the player, with every level modifier's bonus, 0 if they don't have it
     */
    protected int getLevel(Player player) {
        return championsManager.getSkillLevels().getEffectiveLevel(player, this);
    }

    /**
     * @return the level the player's active build gives this skill, without bonuses, 0 if it doesn't hold it
     */
    public int getBuildLevel(Player player) {
        return getSkill(player).map(BuildSkill::getLevel).orElse(0);
    }

    /**
     * @return the levels the player has on top of their build's level for this skill right now, from every level
     * modifier (booster weapon, skill boosts, level augments); 0 if they don't have it
     */
    public int getBonusLevels(Player player) {
        final int buildLevel = getBuildLevel(player);
        return buildLevel <= 0 ? 0 : Math.max(0, getLevel(player) - buildLevel);
    }

    @Override
    public boolean isHolding(Player player) {
        return hasSkill(player) && SkillWeapons.isHolding(player, getType());
    }

    // ---- Modifiable stats (CLANS-211) ----

    /** The player whose modifiers {@link #getValueComponent(SkillStat, IntToDoubleFunction, int)} shows, if any. */
    private static final ThreadLocal<Player> DESCRIPTION_VIEWER = new ThreadLocal<>();

    /**
     * @param player the player using the skill, or null for no one
     * @param base   this skill's own value of {@code stat} for the player's level
     * @return {@code base} with every {@link SkillStatModifier} the player has applied, then the stat's floor
     */
    public double stat(@Nullable Player player, SkillStat stat, double base) {
        final SkillStatService stats = championsManager.getSkillStats();
        return stats == null ? base : stats.apply(player, this, stat, base);
    }

    /**
     * @return this skill's cooldown at {@code level} for {@code player}, in seconds, with their modifiers applied
     * @throws ClassCastException if this skill has no cooldown
     */
    public double getCooldown(@Nullable Player player, int level) {
        return stat(player, SkillStat.COOLDOWN, ((CooldownSkill) this).getCooldown(level));
    }

    /**
     * @return this skill's energy cost at {@code level} for {@code player}, with their modifiers applied, 0 if it
     * costs no energy
     */
    public float getEnergy(@Nullable Player player, int level) {
        final float base;
        if (this instanceof EnergySkill energySkill) {
            base = energySkill.getEnergy(level);
        } else if (this instanceof EnergyChannelSkill channelSkill) {
            base = channelSkill.getEnergy(level);
        } else {
            return 0;
        }
        return (float) stat(player, SkillStat.ENERGY, base);
    }

    /**
     * The description at {@code level} as {@code viewer} sees it: values described with a {@link SkillStat} show
     * the viewer's modifiers.
     *
     * @param viewer the player reading the description, or null for the unmodified values
     */
    public Component[] getDescription(@Nullable Player viewer, int level) {
        final Player previous = DESCRIPTION_VIEWER.get();
        DESCRIPTION_VIEWER.set(viewer);
        try {
            return getDescription(level);
        } finally {
            if (previous == null) {
                DESCRIPTION_VIEWER.remove();
            } else {
                DESCRIPTION_VIEWER.set(previous);
            }
        }
    }

    /**
     * As {@link #getValueComponent(IntToDoubleFunction, int)}, for a value that is {@code stat} of this skill, so it
     * shows the modifiers of the player reading the description (see {@link #getDescription(Player, int)}).
     */
    public Component getValueComponent(SkillStat stat, IntToDoubleFunction method, int level) {
        return getValueComponent(viewed(stat, method), level);
    }

    public Component getValueComponent(SkillStat stat, IntToDoubleFunction method, int level, int decimalPlaces) {
        return getValueComponent(viewed(stat, method), level, decimalPlaces);
    }

    public Component getValueComponent(SkillStat stat, IntToDoubleFunction method, int level, double multiplier, int decimalPlaces) {
        return getValueComponent(viewed(stat, method), level, multiplier, decimalPlaces);
    }

    public Component getValueComponent(SkillStat stat, IntToDoubleFunction method, int level, double multiplier, int decimalPlaces, String suffix) {
        return getValueComponent(viewed(stat, method), level, multiplier, decimalPlaces, suffix);
    }

    private IntToDoubleFunction viewed(SkillStat stat, IntToDoubleFunction method) {
        final Player viewer = DESCRIPTION_VIEWER.get();
        if (viewer == null) {
            return method;
        }
        return level -> stat(viewer, stat, method.applyAsDouble(level));
    }
}
