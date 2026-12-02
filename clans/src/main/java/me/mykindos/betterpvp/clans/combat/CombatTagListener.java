package me.mykindos.betterpvp.clans.combat;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import me.mykindos.betterpvp.core.utilities.model.display.title.TitleComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Random;

@Singleton
public class CombatTagListener implements Listener {
    private final ClientManager clientManager;
    private final EffectManager effectManager;
    private final ClanManager clanManager;

    @Inject
    CombatTagListener(ClientManager clientManager, EffectManager effectManager, ClanManager clanManager) {
        this.clientManager = clientManager;
        this.effectManager = effectManager;
        this.clanManager = clanManager;
    }

    @UpdateEvent(delay = 1000)
    public void showTag() {
        for (final Player player : Bukkit.getOnlinePlayers()) {
            final Gamer gamer = clientManager.search().online(player).getGamer();
            if (gamer.isInCombat()) {
                if (effectManager.hasEffect(player, EffectTypes.VANISH)) return;

                if (!clanManager.isInSafeZone(player)) return; // don't do this if player isn't in a safe zone

                Random rand = UtilMath.RANDOM;

                for (int i = 0; i < 10; i++) {
                    double offsetX = (rand.nextDouble() * 2 - 1) * 0.25;
                    double offsetY = (rand.nextDouble() * 2 - 1) * 0.25;
                    double offsetZ = (rand.nextDouble() * 2 - 1) * 0.25;

                    Particle.CRIT.builder()
                            .location(player.getLocation().add(0, 2.25, 0).add(offsetX, offsetY, offsetZ))
                            .speed(0).receivers(30).spawn();
                }
            }
        }
    }

    @UpdateEvent
    public void showSafetySubtitle() {

        for (final Client client : clientManager.getOnline()) {
            Gamer gamer = client.getGamer();
            Player player = gamer.getPlayer();
            if (player == null) continue;

            if (clanManager.isInSafeZone(player)) {

                Clan playerClan = clanManager.getClanByPlayer(player).orElse(null);
                if (playerClan != null) {
                    if (clanManager.getPillageHandler().getActivePillages().stream().anyMatch(pillage -> pillage.getPillager().getName().equals(playerClan.getName())
                            || pillage.getPillaged().getName().equals(playerClan.getName()))) {
                        Component subtitleText = Component.text("You are not safe here during a pillage!", NamedTextColor.RED);
                        TitleComponent titleComponent = new TitleComponent(0, 0.4, 0, false,
                                g -> Component.text("", NamedTextColor.GRAY),
                                g -> subtitleText);

                        gamer.getTitleQueue().add(10, titleComponent);
                        continue;
                    }
                }

                if (gamer.isInCombat()) {

                    long remainingMillis = DamageLog.EXPIRY - (System.currentTimeMillis() - gamer.getLastDamaged());
                    double remainingSeconds = remainingMillis / 1000.0;

                    Component subtitleText = Component.text("Unsafe for: ", NamedTextColor.GRAY).append(Component.text(String.format("%.1f", remainingSeconds) + "s", NamedTextColor.RED));
                    TitleComponent titleComponent = new TitleComponent(0, 0.4, 0, false,
                            g -> Component.text("", NamedTextColor.GRAY),
                            g -> subtitleText);

                    gamer.getTitleQueue().add(10, titleComponent);

                }
            }
        }

    }

}
