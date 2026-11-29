package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.BuffSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.HealthSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Animals;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.EntityDeathEvent;

import java.util.WeakHashMap;

@Singleton
@BPvPListener
public class Bloodlust extends Skill implements PassiveSkill, BuffSkill, HealthSkill {

    private final DamageLogManager damageLogManager;

    private final WeakHashMap<Player, Long> time = new WeakHashMap<>();
    private final WeakHashMap<Player, Integer> str = new WeakHashMap<>();

    private double baseDuration;

    private double durationIncreasePerLevel;

    private int maxStacks;

    private double health;

    @Inject
    Bloodlust(Champions champions, ChampionsManager championsManager, DamageLogManager damageLogManager) {
        super(champions, championsManager);
        this.damageLogManager = damageLogManager;
    }

    @Override
    public String getName() {
        return "Bloodlust";
    }

    @Override
    public Component[] getDescription(int level) {
        Component health = getValueComponent(this::getHealth, level);
        Component duration = getValueComponent(this::getDuration, level);
        Component stacks = getValueComponent(this::getMaxStacks, level, 0);
        Component[] components = Translations.componentLines(
                "champions.skill.brute.bloodlust.description",
                health,
                duration,
                stacks
        );
        Component strength = Translations.component("champions.skill.effect.strength.name").color(NamedTextColor.WHITE);
        Component[] detail = Translations.componentLines(
                "champions.skill.brute.bloodlust.detail",
                strength,
                Component.text("1.5", NamedTextColor.GREEN)
        );
        Component[] result = new Component[components.length + detail.length];
        System.arraycopy(components, 0, result, 0, components.length);
        System.arraycopy(detail, 0, result, components.length, detail.length);
        return result;
    }

    public double getDuration(int level) {
        return baseDuration + (durationIncreasePerLevel * (level - 1));
    }

    public double getHealth(int level) {
        return health;
    }

    public int getMaxStacks(int level) {
        return maxStacks;
    }

    @Override
    public Role getClassType() {
        return Role.BRUTE;
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        final LivingEntity entity = event.getEntity();
        if (UtilEntity.isPlayerSpawned(entity)) return;
        if (entity instanceof Animals) return;

        DamageLog lastDamager = damageLogManager.getLastDamager(entity);
        if (lastDamager == null) return;
        if (!(lastDamager.getDamager() instanceof Player player)) return;

        int level = getLevel(player);
        if (level > 0) {
            int tempStr = 1;
            if (str.containsKey(player)) {
                tempStr = str.get(player) + 1;
            }
            tempStr = Math.min(tempStr, maxStacks);
            str.put(player, tempStr);
            time.put(player, (long) (System.currentTimeMillis() + getDuration(level) * 1000));

            championsManager.getEffects().addEffect(player, player, EffectTypes.STRENGTH, getName(), tempStr, (long) (getDuration(level) * 1000L), true);
            championsManager.getEffects().addEffect(player, player, EffectTypes.SPEED, getName(), tempStr, (long) (getDuration(level) * 1000), true);
            double actualHealth = UtilEntity.health(player, health);
            championsManager.getClientManager().search().online(player).getStatContainer().incrementStat(ClientStat.HEAL_BLOODLUST, actualHealth);

            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.brute.bloodlust.entered", Component.text(String.valueOf(Math.min(tempStr, maxStacks)), NamedTextColor.YELLOW));
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIFIED_PIGLIN_ANGRY, 2.0F, 0.6F);
        }

    }

    @UpdateEvent(delay = 500)
    public void update() {
        for (Player cur : Bukkit.getOnlinePlayers()) {
            expire(cur);
        }
    }

    public void expire(Player player) {
        if (!time.containsKey(player)) return;

        if (System.currentTimeMillis() > time.get(player)) {
            int tempStr = str.get(player);
            str.remove(player);
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.brute.bloodlust.ended", Component.text(String.valueOf(Math.min(tempStr, maxStacks)), NamedTextColor.YELLOW));
            time.remove(player);
        }

    }

    @Override
    public SkillType getType() {

        return SkillType.PASSIVE_A;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 5.0, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 1.0, Double.class);
        maxStacks = getConfig("maxStacks", 3, Integer.class);
        health = getConfig("health", 10.0, Double.class);
    }
}