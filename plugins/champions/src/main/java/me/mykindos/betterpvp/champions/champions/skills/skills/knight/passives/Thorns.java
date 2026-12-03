package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.WeakHashMap;

@Singleton
@SkillTags({SkillTag.DAMAGE, SkillTag.DEFENSIVE})
public class Thorns extends Skill implements PassiveSkill, Listener {

    private final WeakHashMap<LivingEntity, Long> cd = new WeakHashMap<>();
    private final DamageEventProcessor damageEventProcessor;

    private double internalCooldown;

    private double baseDamage;
    private double damageIncreasePerLevel;

    @Inject
    Thorns(Champions champions, ChampionsManager championsManager, DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Thorns";
    }

    @Override
    public Component[] getDescription(int level) {
        Component damage = getValueComponent(this::getDamage, level);
        Component cooldown = getValueComponent(this::getInternalCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.thorns.description",
                damage,
                cooldown
        );
    }

    public double getDamage(int level) {
        return baseDamage + ((level - 1) * damageIncreasePerLevel);
    }

    public double getInternalCooldown(int level) {
        return internalCooldown;
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.PASSIVE_A;
    }

    @EventHandler
    public void onDamage(DamageEvent event) {
        if (event.isCancelled()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamagee() instanceof Player p)) return;
        if (event.getDamager() == null) return;

        int level = getLevel(p);
        if (level > 0) {
            LivingEntity damager = event.getDamager();
            if (!cd.containsKey(damager)) {
                cd.put(damager, System.currentTimeMillis());
            } else {
                if(UtilTime.elapsed(cd.get(damager), (long) (internalCooldown * 1000L))){
                    damageEventProcessor.processDamageEvent(new DamageEvent(damager, p, null,
                            new SkillDamageCause(this), getDamage(level), getName()));
                    cd.put(damager, System.currentTimeMillis());
                }
            }
        }
    }

    @Override
    public void loadSkillConfig() {
        internalCooldown = getConfig("internalCooldown", 2.0, Double.class);
        baseDamage = getConfig("baseDamage", 1.0, Double.class);
        damageIncreasePerLevel = getConfig("damageIncreasePerLevel", 0.75, Double.class);
    }
}
