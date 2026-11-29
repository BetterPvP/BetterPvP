package me.mykindos.betterpvp.progression.profession.skill.fishing.swiftness;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.progression.profession.fishing.event.PlayerStartFishingEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

@BPvPListener
@Singleton
public class SwiftnessListener implements Listener {

    private final Swiftness skill;

    @Inject
    SwiftnessListener(Swiftness skill) {
        this.skill = skill;
    }

    @EventHandler
    public void onStartFishing(PlayerStartFishingEvent event) {
        if (skill.getSkillLevel(event.getPlayer()) <= 0) return;
        skill.onStartFishing(event);
    }
}
