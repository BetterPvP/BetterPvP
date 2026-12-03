package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

@Singleton
@SkillTags(SkillTag.BUFF)
public class Tranquility extends Skill implements PassiveSkill, Listener {

    private double timeOutOfCombat;
    private double timeOutOfCombatDecreasePerLevel;
    private int regenerationStrength;

    @Inject
    Tranquility(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Tranquility";
    }

    @Override
    public Component[] getDescription(int level) {
        Component time = getValueComponent(this::getTimeOutOfCombat, level);
        Component regen = Translations.component("champions.skill.effect.regeneration",
                Component.text(UtilFormat.getRomanNumeral(regenerationStrength))).color(NamedTextColor.YELLOW);
        return Translations.componentLines(
                "champions.skill.global.tranquility.description",
                time,
                regen
        );
    }

    public double getTimeOutOfCombat(int level) {
        return timeOutOfCombat - ((level - 1) * timeOutOfCombatDecreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return null;
    }

    @Override
    public SkillType getType() {
        return SkillType.GLOBAL;
    }

    @UpdateEvent(delay = 250)
    public void checkTranquility() {
        for (Player cur : Bukkit.getOnlinePlayers()) {
            int level = getLevel(cur);
            if (level > 0) {
                Gamer gamer = championsManager.getClientManager().search().online(cur).getGamer();
                if (UtilTime.elapsed(gamer.getLastDamaged(), (long) getTimeOutOfCombat(level) * 1000)) {
                    championsManager.getEffects().addEffect(cur, EffectTypes.REGENERATION, regenerationStrength, 300L);
                }
            }
        }
    }

    public void loadSkillConfig() {
        timeOutOfCombat = getConfig("timeOutOfCombat", 15.0, Double.class);
        timeOutOfCombatDecreasePerLevel = getConfig("timeOutOfCombatDecreasePerLevel", 5.0, Double.class);
        regenerationStrength = getConfig("regenerationStrength", 1, Integer.class);
    }
}
