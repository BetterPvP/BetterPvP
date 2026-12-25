package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.data.WreathData;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.util.OptionalDouble;

/**
 * Wreath: its config, description and charge display. What it does is {@link WreathInteraction}. A player's charges
 * are kept in their actor scope while they have Wreath equipped, through death, as the skill's map kept them.
 */
@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.HEALTH})
public class Wreath extends Skill {

    /** The player's charges, while they have Wreath equipped. */
    static final ActorKey<WreathData> CHARGES = ActorKey.keptOnDeath("wreath:charges");

    private int maxCharges;
    private int maxChargesIncreasePerLevel;
    private double rechargeSeconds;
    private double rechargeSecondsDecreasePerLevel;
    private double baseSlowDuration;
    private double slowDurationIncreasePerLevel;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private int slowStrength;
    private double healthPerEnemyHit;
    private double healthPerEnemyHitIncreasePerLevel;

    private final ActorStateStore state;

    private final PermanentComponent actionBarComponent = new PermanentComponent(gamer -> {
        final Player player = gamer.getPlayer();
        final WreathData data = player == null ? null : getState().get(player.getUniqueId(), CHARGES).orElse(null);

        // Only display charges in hotbar if holding the weapon
        if (player == null || data == null || !isHolding(player)) {
            return null; // Skip if not online or not charging
        }

        final int currentMaxCharges = getMaxCharges(getLevel(player));
        final int newCharges = data.getCharges();

        return Component.empty().color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD)
                .append(getDisplayName())
                .append(Component.text(" "))
                .append(Component.text("\u25A0".repeat(newCharges)).color(NamedTextColor.GREEN))
                .append(Component.text("\u25A0".repeat(Math.max(0, currentMaxCharges - newCharges))).color(NamedTextColor.RED));
    });

    @Inject
    Wreath(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    ActorStateStore getState() {
        return state;
    }

    @Override
    public OptionalDouble getChargeWait(Player player) {
        final boolean charged = state.get(player.getUniqueId(), CHARGES).filter(data -> data.getCharges() > 0).isPresent();
        return charged ? OptionalDouble.of(0) : OptionalDouble.empty();
    }

    @Override
    public String getName() {
        return "Wreath";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level, 2);
        Component slowRoman = Component.text(UtilFormat.getRomanNumeral(slowStrength), NamedTextColor.GREEN);
        Component slowDuration = getValueComponent(SkillStat.DURATION, this::getSlowDuration, level);
        Component healthPerHit = getValueComponent(this::getHealthPerEnemyHit, level);
        Component maxCharges = getValueComponent(this::getMaxCharges, level);
        Component rechargeSeconds = getValueComponent(SkillStat.COOLDOWN, this::getRechargeSeconds, level);
        return Translations.componentLines("champions.skill.warlock.wreath.description", damage, slowRoman, slowDuration, healthPerHit, maxCharges, rechargeSeconds);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getSlowDuration(int level) {
        return baseSlowDuration + ((level - 1) * slowDurationIncreasePerLevel);
    }

    public double getHealthPerEnemyHit(int level) {
        return healthPerEnemyHit + (level - 1) * healthPerEnemyHitIncreasePerLevel;
    }

    int getSlowStrength() {
        return slowStrength;
    }

    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        state.remove(player.getUniqueId(), CHARGES);
        gamer.getActionBar().remove(actionBarComponent);
    }

    @Override
    public void trackPlayer(Player player, Gamer gamer) {
        if (state.get(player.getUniqueId(), CHARGES).isEmpty()) {
            state.set(player.getUniqueId(), CHARGES, new WreathData());
        }
        gamer.getActionBar().add(900, actionBarComponent);
    }

    public int getMaxCharges(int level) {
        return maxCharges + ((level - 1) * maxChargesIncreasePerLevel);
    }

    public double getRechargeSeconds(int level) {
        return rechargeSeconds - ((level - 1) * rechargeSecondsDecreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.WARLOCK;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @Override
    public void loadSkillConfig() {
        baseSlowDuration = getConfig("baseSlowDuration", 2.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 0.0, Double.class);

        baseDamage = getConfig("baseDamage", 2.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.75, Double.class);

        healthPerEnemyHit = getConfig("healthPerEnemyHit", 2.0, Double.class);
        healthPerEnemyHitIncreasePerLevel = getConfig("healthPerEnemyHitIncreasePerLevel", 0.0, Double.class);

        slowStrength = getConfig("slowStrength", 2, Integer.class);

        maxCharges = getConfig("maxCharges", 3, Integer.class);
        maxChargesIncreasePerLevel = getConfig("maxChargesIncreasePerLevel", 0, Integer.class);

        rechargeSeconds = getConfig("rechargeSeconds", 9.0, Double.class);
        rechargeSecondsDecreasePerLevel = getConfig("rechargeSecondsDecreasePerLevel", 1.0, Double.class);
    }
}
