package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillActions;
import me.mykindos.betterpvp.champions.champions.skills.tags.SkillTags;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.location.Teleports;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.util.Vector;

import java.util.WeakHashMap;

@Singleton
@SkillTags(SkillTag.MOVEMENT)
public class Blink extends Skill implements InteractSkill, CooldownSkill, Listener {

    private final WeakHashMap<Player, Location> loc = new WeakHashMap<>();
    private final WeakHashMap<Player, Long> blinkTime = new WeakHashMap<>();
    private final TeleportRules teleportRules;
    private int maxTravelDistance;
    private int distanceIncreasePerLevel;
    private int deblinkTime;
    private int deblinkTimeIncreasePerLevel;

    @Inject
    Blink(Champions champions, ChampionsManager championsManager, TeleportRules teleportRules) {
        super(champions, championsManager);
        this.teleportRules = teleportRules;
    }


    @Override
    public String getName() {
        return "Blink";
    }

    @Override
    public Component[] getDescription(int level) {
        Component dist = getValueComponent(SkillStat.RANGE, this::getMaxTravelDistance, level, 0);
        Component deblink = getValueComponent(this::getDeblinkTime, level, 0);
        Component cooldown = getValueComponent(SkillStat.COOLDOWN, this::getCooldown, level);
        return Translations.componentLines(
                "champions.skill.assassin.blink.description",
                dist,
                deblink,
                cooldown
        );
    }

    public int getDeblinkTime(int level){
        return deblinkTime + (level - 1) * deblinkTimeIncreasePerLevel;
    }

    public int getMaxTravelDistance(int level){
        return maxTravelDistance + ((level-1) * distanceIncreasePerLevel);
    }

    @Override
    public Role getClassType() {
        return Role.ASSASSIN;
    }

    @Override
    public SkillType getType() {
        return SkillType.AXE;
    }

    @EventHandler
    public void onCustomDamage(DamageEvent event) {
        if (event.getBukkitCause() != DamageCause.SUFFOCATION) return;
        if (event.getDamager() == null) return;
        if (!(event.getDamagee() instanceof Player player)) return;

        if (blinkTime.containsKey(player)) {
            if (!UtilTime.elapsed(blinkTime.get(player), 500)) {
                deblink(player, true);
            }

        }
    }


    public void deblink(Player player, boolean force) {
        UtilServer.runTaskLater(champions, () -> {
            if (!championsManager.getCooldowns().hasCooldown(player, "Deblink") || force) {

                if (!force) {
                    UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.assassin.blink.deblink", Translations.component("champions.skill.assassin.blink.deblink-name", Component.text(String.valueOf(getLevel(player)))).color(NamedTextColor.GREEN));
                } else {
                    UtilMessage.message(player, getClassType().getDisplayName(), "champions.skill.assassin.blink.invalid-location");
                    championsManager.getCooldowns().removeCooldown(player, "Blink", true);
                    championsManager.getCooldowns().use(player, "Blink", 2, true);
                }

                Location target = this.loc.remove(player);
                if(target == null) return;

                float currentYaw = player.getLocation().getYaw();
                float currentPitch = player.getLocation().getPitch();

                drawBlinkLine(player.getLocation(), target);

                target.setYaw(currentYaw);
                target.setPitch(currentPitch);

                player.teleport(target);
                player.setFallDistance(0);
                player.getWorld().playEffect(player.getLocation(), Effect.BLAZE_SHOOT, 0);
            }
        }, 1);
    }


    @Override
    public boolean canUse(Player player) {
        int level = getLevel(player);
        if ((loc.containsKey(player)) && (blinkTime.containsKey(player))
                && (!UtilTime.elapsed(blinkTime.get(player), getDeblinkTime(level) * 1000L))) {
            deblink(player, false);
            return false;
        }
        return true;
    }


    @Override
    public double getBaseCooldown(int level) {

        return cooldown - ((level - 1) * cooldownDecreasePerLevel);
    }


    @Override
    public boolean activate(Player player, int level) {
        double maxDistance = stat(player, SkillStat.RANGE, getMaxTravelDistance(level));
        final Location origin = player.getLocation();
        Teleports.teleportForward(teleportRules, player, maxDistance, false, success -> {
            if (!Boolean.TRUE.equals(success)) {
                return;
            }

            final Location lineStart = origin.add(0.0, player.getHeight() / 2, 0.0);
            final Location lineEnd = player.getLocation().clone().add(0.0, player.getHeight() / 2, 0.0);
            drawBlinkLine(lineStart, lineEnd);

            blinkTime.put(player, System.currentTimeMillis());
            loc.put(player, origin);

            championsManager.getCooldowns().use(player, "Deblink", 0.25, false);
            player.getWorld().playEffect(origin, Effect.BLAZE_SHOOT, 0);
            player.getWorld().playEffect(lineEnd, Effect.BLAZE_SHOOT, 0);
        });
        return true;
    }


    private void drawBlinkLine(Location from, Location to) {
        World world = from.getWorld();
        double distance = from.distance(to);
        Vector vector = to.toVector().subtract(from.toVector()).normalize().multiply(0.1);
        Location location = from.clone();

        for (double length = 0; length < distance; length += 0.1) {
            world.spawnParticle(Particle.LARGE_SMOKE, location, 0, 0, 0, 0, 0);
            location.add(vector);
        }
    }

    @Override
    public void loadSkillConfig(){
        maxTravelDistance = getConfig("maxTravelDistance", 14, Integer.class);
        distanceIncreasePerLevel = getConfig("distanceIncreasePerLevel", 0, Integer.class);
        deblinkTime = getConfig("deblinkTime", 4, Integer.class);
        deblinkTimeIncreasePerLevel = getConfig("deblinkTimeIncreasePerLevel", 0, Integer.class);
    }

    @Override
    public Action[] getActions() {
        return SkillActions.RIGHT_CLICK;
    }
}
