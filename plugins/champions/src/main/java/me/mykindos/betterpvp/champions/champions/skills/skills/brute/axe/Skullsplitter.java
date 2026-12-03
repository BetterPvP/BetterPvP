package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.data.SkullsplitterProjectile;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.DamageSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.OffensiveSkill;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTag;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;

@Singleton
@Getter
@SkillTags(SkillTag.PROJECTILE)
public class Skullsplitter extends Skill implements InteractSkill, Listener, CooldownSkill, OffensiveSkill, DamageSkill {

    private final WeakHashMap<Player, SkullsplitterProjectile> data = new WeakHashMap<>();
    private final EffectManager effectManager;
    private final DamageEventProcessor damageEventProcessor;
    private double baseBleedSeconds;
    private double bleedSecondsPerLevel;
    private double duration;
    private double hitboxSize;
    private double pullStrength;
    private double projectileSpeed;

    @Inject
    Skullsplitter(Champions champions, ChampionsManager championsManager, EffectManager effectManager,
                  DamageEventProcessor damageEventProcessor) {
        super(champions, championsManager);
        this.effectManager = effectManager;
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    public String getName() {
        return "Skullsplitter";
    }

    @Override
    public Component[] getDescription(int level) {
        Component bleed = getValueComponent(this::getBleedSeconds, level);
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

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }

    @Override
    public boolean activate(Player player, int level) {
        if (!isHolding(player)) return false;

        SkullsplitterProjectile existing = data.remove(player);
        if (existing != null) {
            existing.remove();
        }

        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.6F, 1.6F);

        Vector perpendicularAxis = player.getLocation().getDirection().crossProduct(new Vector(0, 1, 0)).normalize();
        Location rightHandPosition = player.getLocation().add(0, 1, 0).add(perpendicularAxis.multiply(0.3));

        Vector direction = player.getLocation().getDirection().normalize();
        direction.add(new Vector(0, Math.sin(Math.toRadians(8)), 0));
        direction.normalize().multiply(getProjectileSpeed());
        SkullsplitterProjectile projectile = new SkullsplitterProjectile(
                player,
                getHitboxSize(),
                rightHandPosition,
                (long) (getDuration() * 1000),
                new ItemStack(Material.MACE),
                getBleedSeconds(level),
                getPullStrength(),
                this,
                effectManager
        , damageEventProcessor);
        projectile.redirect(direction);

        data.put(player, projectile);
        return true;
    }

    @UpdateEvent
    public void tick() {
        Iterator<Map.Entry<Player, SkullsplitterProjectile>> iterator = data.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<Player, SkullsplitterProjectile> entry = iterator.next();
            Player player = entry.getKey();
            SkullsplitterProjectile data = entry.getValue();

            if (player == null || !player.isOnline() || !hasSkill(player) || data.isMarkForRemoval() || data.isExpired() || player.getGameMode() == GameMode.SPECTATOR) {
                data.remove();
                iterator.remove();
                continue; // Remove if no player is not online, no skill, or expired
            }

            data.tick();
        }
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