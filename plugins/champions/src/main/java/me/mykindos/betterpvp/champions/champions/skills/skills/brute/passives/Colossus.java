package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;


@Singleton
@SkillTags(SkillTag.UTILITY)
public class Colossus extends Skill implements PassiveSkill {

    private double reductionPerLevel;

    @Inject
    Colossus(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Colossus";
    }

    @Override
    public Component[] getDescription(int level) {
        Component reduction = Component.text(
                UtilFormat.formatNumber(reductionPerLevel * level * 100, 0, true) + "%",
                NamedTextColor.YELLOW
        );
        return Translations.componentLines(
                "champions.skill.brute.colossus.description",
                reduction
        );
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @Override
    public SkillType getType() {

        return SkillType.PASSIVE_B;
    }

    @EventHandler
    public void onCustomVelocity(CustomEntityVelocityEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event.getVelocityType() != VelocityType.KNOCKBACK && event.getVelocityType() != VelocityType.KNOCKBACK_CUSTOM) return;

        int level = getLevel(player);
        if (level > 0) {
            event.setVector(event.getVector().multiply(1 - ((reductionPerLevel) * level)));
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BELL_USE, 1f, 2f);
            spawnParticles(player);
        }
    }

    private void spawnParticles(Player player) {
        Particle.BLOCK.builder()
                .location(player.getLocation().clone().add(0, player.getHeight()/2, 0))
                .data(Material.CHISELED_STONE_BRICKS.createBlockData())
                .receivers(32)
                .count(6)
                .spawn();
    }

    @Override
    public void loadSkillConfig(){
        reductionPerLevel = getConfig("reductionPerLevel", 0.15, Double.class);
    }

}
