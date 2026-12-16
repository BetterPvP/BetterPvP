package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Skullsplitter: its config and description. What it does is {@link SkullsplitterInteraction}.
 */
@Singleton
@Getter
@SkillTags({SkillTag.PROJECTILE, SkillTag.DAMAGE, SkillTag.OFFENSIVE})
public class Skullsplitter extends Skill implements CooldownSkill {

    @Getter(lombok.AccessLevel.NONE)
    private final SkillProjectiles projectiles;
    private double baseBleedSeconds;
    private double bleedSecondsPerLevel;
    private double duration;
    private double hitboxSize;
    private double pullStrength;
    private double projectileSpeed;

    @Inject
    Skullsplitter(Champions champions, ChampionsManager championsManager, SkillProjectiles projectiles) {
        super(champions, championsManager);
        this.projectiles = projectiles;
    }

    @Override
    public String getName() {
        return "Skullsplitter";
    }

    @Override
    public Component[] getDescription(int level) {
        Component bleed = getValueComponent(SkillStat.DURATION, this::getBleedSeconds, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.brute.skullsplitter.description",
                bleed,
                cooldown
        );
    }

    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    public double getBleedSeconds(int level) {
        return baseBleedSeconds + (bleedSecondsPerLevel * (level - 1));
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    /**
     * Unequipping the skill takes a thrown axe away, as the listener skill's updater did.
     */
    @Override
    public void invalidatePlayer(Player player, Gamer gamer) {
        projectiles.discard(player, this);
    }

    @Override
    public void loadSkillConfig() {
        baseBleedSeconds = getConfig("baseBleedSeconds", 4.0, Double.class);
        bleedSecondsPerLevel = getConfig("bleedSecondsPerLevel", 0.5, Double.class);
        pullStrength = getConfig("pullStrength", 5.0, Double.class);
        projectileSpeed = getConfig("projectileSpeed", 20.0, Double.class);
        duration = getConfig("duration", 10.0, Double.class);
        hitboxSize = getConfig("hitboxSize", 0.6, Double.class);
    }
}
