package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;


import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.data.RiposteData;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DefensiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.HealthSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;


@Singleton
@SkillTags(SkillTag.MELEE)
public class Riposte extends ChannelSkill implements CooldownSkill, InteractSkill, OffensiveSkill, DamageSkill, HealthSkill, DefensiveSkill {

    private final HashMap<UUID, Long> handRaisedTime = new HashMap<>();
    private final HashMap<UUID, RiposteData> riposteData = new HashMap<>();

    private double baseDuration;

    private double durationIncreasePerLevel;

    private double baseBonusDamageDuration;

    private double bonusDamageDurationIncreasePerLevel;

    private double baseBonusDamage;

    private double bonusDamageIncreasePerLevel;

    private double baseHealing;

    private double healingIncreasePerLevel;

    @Inject
    Riposte(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }

    @Override
    public String getName() {
        return "Riposte";
    }

    @Override
    public Component[] getDescription(int level) {
        Component duration = getValueComponent(this::getDuration, level);
        Component healing = getValueComponent(this::getHealing, level);
        Component bonusDamage = getValueComponent(this::getBonusDamage, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.knight.riposte.description",
                duration,
                healing,
                bonusDamage,
                cooldown
        );
    }

    public double getDuration(int level) {
        return baseDuration + ((level - 1) * durationIncreasePerLevel);
    }

    long getWindowMillis(int level) {
        return (long) (getDuration(level) * 1000);
    }

    public double getBonusDamage(int level) {
        return baseBonusDamage + ((level - 1) * bonusDamageIncreasePerLevel);
    }

    public double getBonusDamageDuration(int level) {
        return baseBonusDamageDuration + ((level - 1) * bonusDamageDurationIncreasePerLevel);
    }

    public double getHealing(int level) {
        return baseHealing + ((level - 1) * healingIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.KNIGHT;
    }

    @Override
    public SkillType getType() {
        return SkillType.SWORD;
    }

    @EventHandler (priority = EventPriority.HIGHEST)
    public void onRiposte(DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamagee() instanceof Player player)) return;
        if (!active.contains(player.getUniqueId())) return;
        if (event.getDamager() == null) return;
        if (!player.isHandRaised()) return;
        LivingEntity ent = event.getDamager();

        int level = getLevel(player);
        if (level > 0) {
            event.setKnockback(false);
            event.addModifier(new SkillDamageModifier.Multiplier(this, 0));
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 2.0f, 1.3f);

            double newHealth = getHealing(level);
            double actualHeal = UtilEntity.health(player, newHealth);
            championsManager.getClientManager().search().online(player).getStatContainer().incrementStat(ClientStat.HEAL_RIPOSTE, actualHeal);

            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.used", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            if (ent instanceof Player target) {
                UtilMessage.message(target, getClassType().getDisplayName(), "champions.skill.knight.riposte.target-used", Component.text(player.getName(), NamedTextColor.YELLOW), getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(level), NamedTextColor.GREEN));
            }

            active.remove(player.getUniqueId());
            handRaisedTime.remove(player.getUniqueId());

            riposteData.put(player.getUniqueId(), new RiposteData(System.currentTimeMillis(), getBonusDamage(level)));

        }
    }

    @EventHandler
    public void onAttack(DamageEvent event) {
        if (event.isCancelled()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamager() instanceof Player player)) return;
        if (!riposteData.containsKey(player.getUniqueId())) return;

        RiposteData data = riposteData.remove(player.getUniqueId());
        event.addModifier(new SkillDamageModifier.Flat(this, data.getBoostedDamage()));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 2.0f, 1.0f);
    }

    @Override
    public boolean activate(Player player, int level) {
        // A raise timer left from an earlier use would fail this one at once
        handRaisedTime.remove(player.getUniqueId());
        active.add(player.getUniqueId());
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 2.0f, 1.3f);

        Particle.LARGE_SMOKE.builder().location(player.getLocation().add(0, 0.25, 0)).receivers(20).speed(0).spawn();
        return true;
    }

    @UpdateEvent
    public void onUpdate() {
        Iterator<UUID> it = active.iterator();

        while (it.hasNext()) {
            final UUID id = it.next();
            Player player = Bukkit.getPlayer(id);
            if (player != null) {

                if (player.isHandRaised() && !handRaisedTime.containsKey(player.getUniqueId())) {
                    handRaisedTime.put(player.getUniqueId(), System.currentTimeMillis());
                    continue;
                }

                if (riposteData.containsKey(player.getUniqueId())) continue;

                if (!player.isHandRaised() && handRaisedTime.containsKey(player.getUniqueId())) {
                    failRiposte(player);
                    it.remove();
                    continue;
                }

                int level = getLevel(player);
                if (level <= 0) {
                    handRaisedTime.remove(id);
                    it.remove();
                    continue;
                }

                if (player.isHandRaised()
                        && UtilTime.elapsed(handRaisedTime.getOrDefault(player.getUniqueId(), 0L), getWindowMillis(level))) {
                    failRiposte(player);
                    it.remove();
                }
            } else {
                handRaisedTime.remove(id);
                it.remove();
            }
        }
    }

    @Override
    public void onCancel(Player player) {
        handRaisedTime.remove(player.getUniqueId());
    }

    private void failRiposte(Player player) {
        handRaisedTime.remove(player.getUniqueId());
        UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.failed", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(getLevel(player)), NamedTextColor.GREEN));
        player.getWorld().playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 2.0f, 1.0f);
    }

    @UpdateEvent
    public void processBoostedPlayers() {
        Iterator<Map.Entry<UUID, RiposteData>> boostedIterator = riposteData.entrySet().iterator();
        while (boostedIterator.hasNext()) {
            Map.Entry<UUID, RiposteData> next = boostedIterator.next();

            UUID uuid = next.getKey();
            RiposteData riposteData = next.getValue();

            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                boostedIterator.remove();
                continue;
            }
            int level = getLevel(player);
            if (UtilTime.elapsed(riposteData.getBoostedAttackTime(), (long) (getBonusDamageDuration(level) * 1000))) {
                UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.knight.riposte.lost-boost");
                player.getWorld().playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 2.0f, 1.0f);
                boostedIterator.remove();
            }

        }

    }

    @EventHandler
    public void onRiposteDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        riposteData.remove(player.getUniqueId());
        active.remove(player.getUniqueId());
    }

    @EventHandler
    public void onPlayerLogout(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        active.remove(player.getUniqueId());
        riposteData.remove(player.getUniqueId());
    }


    @Override
    public double getBaseCooldown(int level) {
        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }


    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public void loadSkillConfig() {
        baseDuration = getConfig("baseDuration", 0.75, Double.class);
        durationIncreasePerLevel = getConfig("durationIncreasePerLevel", 0.0, Double.class);

        baseBonusDamageDuration = getConfig("baseBonusDamageDuration", 2.0, Double.class);
        bonusDamageDurationIncreasePerLevel = getConfig("bonusDamageDurationIncreasePerLevel", 0.0, Double.class);

        baseBonusDamage = getConfig("baseBonusDamage", 1.0, Double.class);
        bonusDamageIncreasePerLevel = getConfig("bonusDamageIncreasePerLevel", 0.5, Double.class);

        baseHealing = getConfig("baseHealing", 2.5, Double.class);
        healingIncreasePerLevel = getConfig("healingIncreasePerLevel", 2.5, Double.class);
    }
}
