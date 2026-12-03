package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;

import java.util.HashMap;
import java.util.UUID;

@Singleton
@SkillTags(SkillTag.DEFENSIVE)
public class Deflection extends Skill implements PassiveSkill {


    private double timeBetweenCharges;
    private double timeBetweenChargesDecreasePerLevel;
    private double timeOutOfCombat;
    private double timeOutOfCombatDecreasePerLevel;
    private int baseCharges;
    private int chargesIncreasePerLevel;
    private double baseDamageReduction;
    private double damageReductionIncreasePerLevel;

    private final HashMap<UUID, Integer> charges = new HashMap<>();

    @Inject
    Deflection(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Deflection";
    }

    @Override
    public Component[] getDescription(int level) {
        Component timeBetween = getValueComponent(this::getTimeBetweenCharges, level);
        Component maxCharges = Component.text(
                String.valueOf(getMaxCharges(level)),
                NamedTextColor.YELLOW
        );
        Component timeOutOfCombat = getValueComponent(this::getTimeOutOfCombat, level);
        Component reduction = getValueComponent(this::getDamageReductionPerCharge, level);
        return Translations.componentLines(
                "champions.skill.knight.deflection.description",
                timeBetween,
                maxCharges,
                timeOutOfCombat,
                reduction
        );
    }

    public int getMaxCharges(int level) {
        return baseCharges + ((level - 1) * chargesIncreasePerLevel);
    }

    public double getTimeBetweenCharges(int level) {
        return timeBetweenCharges - ((level - 1) * timeBetweenChargesDecreasePerLevel);
    }

    public double getDamageReductionPerCharge(int level) {
        return baseDamageReduction + ((level - 1) * damageReductionIncreasePerLevel);
    }

    public double getTimeOutOfCombat(int level) {
        return timeOutOfCombat - ((level - 1) * timeOutOfCombatDecreasePerLevel);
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
        if (!(event.getDamagee() instanceof Player player)) return;
        if (!charges.containsKey(player.getUniqueId())) return;

        int level = getLevel(player);
        if (level > 0) {
            int charge = charges.remove(player.getUniqueId());
            event.addModifier(new SkillDamageModifier.Flat(this, -charge));;

        }
    }

    @UpdateEvent(delay = 250)
    public void addCharge() {

        for (Player cur : Bukkit.getOnlinePlayers()) {
            int level = getLevel(cur);
            if (level > 0) {
                if (charges.containsKey(cur.getUniqueId())) {
                    Gamer gamer = championsManager.getClientManager().search().online(cur).getGamer();
                    if (UtilTime.elapsed(gamer.getLastDamaged(), (long) getTimeOutOfCombat(level) * 1000)) {
                        if (!championsManager.getCooldowns().use(cur, getName(), getTimeBetweenCharges(level), false)) return;
                        int charge = charges.get(cur.getUniqueId());
                        if (charge < getMaxCharges(level)) {
                            charge = Math.min(getMaxCharges(level), charge + 1);
                            UtilMessage.message(cur, getClassType().getDisplayName(), "champions.skill.knight.deflection.charge", Component.text(String.valueOf(charge), NamedTextColor.YELLOW));
                            charges.put(cur.getUniqueId(), charge);
                        }
                    }
                } else {
                    charges.put(cur.getUniqueId(), 0);
                }
            } else {
                charges.remove(cur.getUniqueId());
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
        timeOutOfCombat = getConfig("timeOutOfCombat", 2.0, Double.class);
        timeOutOfCombatDecreasePerLevel = getConfig("timeOutOfCombatDecreasePerLevel", 0.0, Double.class);
        baseCharges = getConfig("baseCharges", 1, Integer.class);
        chargesIncreasePerLevel = getConfig("chargesIncreasePerLevel", 1, Integer.class);
        baseDamageReduction = getConfig("baseDamageReduction", 1.0, Double.class);
        damageReductionIncreasePerLevel = getConfig("damageReductionIncreasePerLevel", 0.0, Double.class);
    }

}
