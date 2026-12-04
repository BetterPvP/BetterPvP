package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Tri-Shot: its config, description and the action bar of tridents left. What it does is
 * {@link TriShotInteraction}. A player's volley is kept in the actor scope while it lasts.
 */
@Singleton
@SkillTags({SkillTag.PROJECTILE, SkillTag.OFFENSIVE})
public class TriShot extends Skill implements PreparedArrowSkill {

    /** The player's volley, from the click that readies it until its last trident is thrown. */
    static final ActorKey<Volley> VOLLEY = ActorKey.of("tri-shot:volley");

    private final ActorStateStore state;

    private int baseNumTridents;
    private int numTridentsIncreasePerLevel;
    private double baseDamage;
    private double damageIncreasePerLevel;
    private double tridentDelay;

    private final PermanentComponent actionBarComponent = new PermanentComponent(gamer -> {
        final Player player = gamer.getPlayer();
        final Volley volley = player == null ? null : getState().get(player.getUniqueId(), VOLLEY).orElse(null);
        if (volley == null || !isHolding(player)) {
            return null;
        }
        final int total = volley.getTotal();
        final int left = Math.max(0, total - volley.getShot());
        return Component.empty().color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD)
                .append(getDisplayName())
                .append(Component.text(" "))
                .append(Component.text("■".repeat(left)).color(NamedTextColor.GREEN))
                .append(Component.text("■".repeat(Math.max(0, total - left))).color(NamedTextColor.RED));
    });

    @Inject
    TriShot(Champions champions, ChampionsManager championsManager, ActorStateStore state) {
        super(champions, championsManager);
        this.state = state;
    }

    private ActorStateStore getState() {
        return state;
    }

    @Override
    public String getName() {
        return "Tri-Shot";
    }

    @Override
    public Component[] getDescription(int level) {
        Component numTridents = getValueComponent(this::getNumTridents, level, 0);
        Component damage = getValueComponent(SkillStat.DAMAGE, this::getDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines("champions.skill.ranger.tri-shot.description", numTridents, damage, cooldown);
    }

    public int getNumTridents(int level) {
        return baseNumTridents + ((level - 1) * numTridentsIncreasePerLevel);
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getTridentDelay() {
        return tridentDelay;
    }

    /** Shows the volley's tridents on the player's action bar. */
    void showVolley(@NotNull Player player) {
        final Gamer gamer = championsManager.getClientManager().search().online(player).getGamer();
        gamer.getActionBar().add(50, actionBarComponent);
    }

    /** Takes the volley off the player's action bar. */
    void hideVolley(@NotNull Player player) {
        final Gamer gamer = championsManager.getClientManager().search().online(player).getGamer();
        gamer.getActionBar().remove(actionBarComponent);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {
        return SkillType.BOW;
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public void loadSkillConfig() {
        baseNumTridents = getConfig("baseNumTridents", 3, Integer.class);
        numTridentsIncreasePerLevel = getConfig("numTridentsIncreasePerLevel", 0, Integer.class);
        baseDamage = getConfig("baseDamage", 1.5, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.75, Double.class);
        tridentDelay = getConfig("tridentDelay", 0.2, Double.class);
    }

    /**
     * A readied volley: how many tridents it throws, how many it has thrown, when the last one went, and what each
     * one carries.
     */
    @Getter
    static final class Volley {
        private final int total;
        private final ProjectileModifiers modifiers;
        private int shot;
        @Setter
        private long lastShot;

        Volley(int total, @NotNull ProjectileModifiers modifiers) {
            this.total = total;
            this.modifiers = modifiers;
        }

        void shoot(long now) {
            shot++;
            lastShot = now;
        }
    }
}
