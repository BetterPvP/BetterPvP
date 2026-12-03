package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;


import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;

import java.util.WeakHashMap;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@SkillTags(SkillTag.MELEE)
public class Swordsmanship extends Skill implements PassiveSkill, OffensiveSkill, DamageSkill {

    private double timeBetweenCharges;
    private double timeBetweenChargesDecreasePerLevel;
    private double timeOutOfCombat;
    private double timeOutOfCombatDecreasePerLevel;
    private double baseDamagePerCharge;
    private double damageIncreasePerLevel;


    private final WeakHashMap<Player, Integer> charges = new WeakHashMap<>();

    @Inject
    Swordsmanship(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Swordsmanship";
    }

    @Override
    public Component[] getDescription(int level) {
        Component timeBetween = getValueComponent(this::getTimeBetweenCharges, level);
        Component maxCharges = Component.text(
                String.valueOf(getMaxCharges(level)),
                NamedTextColor.YELLOW
        );
        Component timeOutOfCombat = getValueComponent(this::getTimeOutOfCombat, level);
        Component damagePerCharge = Component.text(
                UtilFormat.formatNumber(getDamage(1, level), 1, true),
                NamedTextColor.YELLOW
        );
        return Translations.componentLines(
                "champions.skill.knight.swordsmanship.description",
                timeBetween,
                maxCharges,
                timeOutOfCombat,
                damagePerCharge
        );
    }

    public double getDamage(int charge, int level) {
        return (baseDamagePerCharge + ((level - 1) * damageIncreasePerLevel)) * charge;
    }

    public double getTimeOutOfCombat(int level) {
        return timeOutOfCombat - ((level - 1) * timeOutOfCombatDecreasePerLevel);
    }

    public double getTimeBetweenCharges(int level) {
        return timeBetweenCharges;
    }

    public int getMaxCharges(int level) {
        return level;
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(DamageEvent event) {
        if (event.isCancelled()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamager() instanceof Player player)) return;
        if (!charges.containsKey(player)) return;
        if (!SkillWeapons.isHolding(player, SkillType.SWORD)) return;

        int level = getLevel(player);
        if (level > 0) {
            int charge = charges.get(player);
            event.addModifier(new SkillDamageModifier.Flat(this, getDamage(charge, level)));
            charges.remove(player);
        }
    }

    @UpdateEvent(delay = 250)
    public void addCharge() {

        for(Client client : championsManager.getClientManager().getLoaded()) {
            Player cur = client.getGamer().getPlayer();
            if(cur == null) continue;

            int level = getLevel(cur);
            if (level > 0) {
                if (charges.containsKey(cur)) {
                    Gamer gamer = championsManager.getClientManager().search().online(cur).getGamer();
                    if (UtilTime.elapsed(gamer.getLastDamaged(), (long) getTimeOutOfCombat(level))) {
                        if (!championsManager.getCooldowns().use(cur, getName(), timeBetweenCharges, false)) return;
                        int charge = charges.get(cur);
                        if (charge < level) {
                            charge = Math.min(level, charge + 1);
                            UtilMessage.message(cur, getClassType().getDisplayName(), "champions.skill.knight.swordsmanship.charge", Component.text(String.valueOf(charge), NamedTextColor.YELLOW));
                            charges.put(cur, charge);
                        }
                    }
                } else {
                    charges.put(cur, 0);
                }
            }
        }
    }

    @Override
    public boolean enabledInSpectator() {
        return true;
    }

    @Override
    public void loadSkillConfig() {
        timeBetweenCharges = getConfig("timeBetweenCharges", 2.0, Double.class);
        timeBetweenChargesDecreasePerLevel = getConfig("timeBetweenChargesDecreasePerLevel", 0.0, Double.class);
        timeOutOfCombat = getConfig("timeOutOfCombat", 2.5, Double.class);
        timeOutOfCombatDecreasePerLevel = getConfig("timeOutOfCombatDecreasePerLevel", 0d, Double.class);
        baseDamagePerCharge = getConfig("baseDamagePerCharge", 1.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.0, Double.class);
    }

}
