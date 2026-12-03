package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.util.Vector;

import java.util.Iterator;
import java.util.UUID;
import java.util.WeakHashMap;

@Singleton
@SkillTags({SkillTag.MOVEMENT, SkillTag.DEFENSIVE})
public class Disengage extends ChannelSkill implements CooldownSkill, InteractSkill {

    private final WeakHashMap<UUID, Long> handRaisedTime = new WeakHashMap<>();

    private double baseSlowDuration;
    private double slowDurationIncreasePerLevel;
    private double baseChannelDuration;
    private double channelDurationIncreasePerLevel;
    private int slowStrength;

    @Inject
    Disengage(Champions champions, ChampionsManager championsManager) {
        super(champions, championsManager);
    }


    @Override
    public String getName() {
        return "Disengage";
    }

    @Override
    public Component[] getDescription(int level) {
        Component channelDuration = getValueComponent(this::getChannelDuration, level);
        Component slowDuration = getValueComponent(this::getSlowDuration, level);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        Component slownessIV = Translations.component("champions.skill.effect.slowness",
                Component.text("IV")).color(NamedTextColor.WHITE);
        return Translations.componentLines("champions.skill.ranger.disengage.description", channelDuration, slowDuration, cooldown, slownessIV);
    }

    public double getSlowDuration(int level) {
        return baseSlowDuration + ((level - 1) * slowDurationIncreasePerLevel);
    }

    public double getChannelDuration(int level) {
        return baseChannelDuration + ((level - 1) * channelDurationIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.RANGER;
    }

    @Override
    public SkillType getType() {

        return SkillType.SWORD;
    }

    @EventHandler (priority = EventPriority.HIGHEST)
    public void onDamage(DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!(event.getDamagee() instanceof Player damagee)) return;
        if (!active.contains(damagee.getUniqueId())) return;

        int level = getLevel(damagee);

        long startTime = handRaisedTime.getOrDefault(damagee.getUniqueId(), 0L);
        if (!UtilTime.elapsed(startTime, (long) getChannelDuration(level) * 1000L)) {
            damagee.getWorld().playSound(damagee.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 2.0f, 2.0f);
            LivingEntity ent = event.getDamager();
            Vector vec = ent.getLocation().getDirection();

            event.setKnockback(false);
            event.addModifier(new SkillDamageModifier.Multiplier(this, 0));

            VelocityData velocityData = new VelocityData(vec, 2.2, true, 0, 0.4, 1.5, true);
            UtilVelocity.velocity(damagee, event.getDamager(), velocityData);

            championsManager.getEffects().addEffect(damagee, EffectTypes.NO_FALL, 3000);
            championsManager.getEffects().addEffect(ent, damagee, EffectTypes.SLOWNESS, slowStrength, (long) (getSlowDuration(level) * 1000));
            UtilMessage.message(damagee, getClassType().getDisplayName(), "champions.skill.ranger.disengage.success");

            active.remove(damagee.getUniqueId());
            handRaisedTime.remove(damagee.getUniqueId());
        }
    }

    @UpdateEvent
    public void onUpdate() {
        Iterator<UUID> it = active.iterator();
        while (it.hasNext()) {
            UUID playerId = it.next();
            Player player = Bukkit.getPlayer(playerId);

            if (player == null) {
                resetPlayerState(it, playerId, player);
                continue;
            }

            Gamer gamer = championsManager.getClientManager().search().online(player).getGamer();
            if (!gamer.isHoldingRightClick()) {
                resetPlayerState(it, playerId, player);
                continue;
            }

            long startTime = handRaisedTime.getOrDefault(playerId, System.currentTimeMillis());

            if (UtilTime.elapsed(startTime, (long) getChannelDuration(getLevel(player)) * 1000L)) {
                resetPlayerState(it, playerId, player);
            } else {
                handRaisedTime.put(playerId, startTime);
            }
        }
    }

    private void resetPlayerState(Iterator<UUID> iterator, UUID playerId, Player player) {
        iterator.remove();
        handRaisedTime.remove(playerId);
        if (player != null) {
            UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.failed", getDisplayName().color(NamedTextColor.GREEN), Component.text(String.valueOf(getLevel(player)), NamedTextColor.GREEN));
        }
    }

    @Override
    public double getBaseCooldown(int level) {

        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }

    @Override
    public boolean activate(Player player, int level) {
        UUID playerId = player.getUniqueId();
        active.add(playerId);
        handRaisedTime.put(playerId, System.currentTimeMillis());
        return true;
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public void loadSkillConfig() {
        baseSlowDuration = getConfig("baseSlowDuration", 2.0, Double.class);
        slowDurationIncreasePerLevel = getConfig("slowDurationIncreasePerLevel", 1.0, Double.class);

        baseChannelDuration = getConfig("baseChannelDuration", 1.0, Double.class);
        channelDurationIncreasePerLevel = getConfig("channelDurationincreasePerLevel", 0.0, Double.class);

        slowStrength = getConfig("slowStrength", 4, Integer.class);
    }
}
