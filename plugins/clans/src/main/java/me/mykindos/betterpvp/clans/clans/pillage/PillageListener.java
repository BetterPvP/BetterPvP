package me.mykindos.betterpvp.clans.clans.pillage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.alert.ClanAlerts;
import me.mykindos.betterpvp.clans.clans.insurance.Insurance;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageEndEvent;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageStartEvent;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageTrackedEvent;
import me.mykindos.betterpvp.clans.clans.repository.ClanInsuranceStore;
import me.mykindos.betterpvp.clans.clans.writer.ClanBank;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessage;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.delayedactions.events.ClanCoreTeleportEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilSound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;

import java.text.DecimalFormat;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Singleton
@CustomLog
public class PillageListener implements Listener {

    private final TypedConfig<PillageConfig> pillageConfig;

    private static final DecimalFormat df = new DecimalFormat("0.0");


    private final Clans clans;
    private final PillageHandler pillageHandler;
    private final ClanManager clanManager;
    private final DamageLogManager damageLogManager;
    private final OfflineMessagesHandler offlineMessagesHandler;
    private final ClanBank bank;
    private final ClanAlerts alerts;
    private final ClanInsuranceStore insuranceStore;

    @Inject
    PillageListener(Clans clans, ClanManager clanManager, PillageHandler pillageHandler, DamageLogManager damageLogManager, OfflineMessagesHandler offlineMessagesHandler, ClanAlerts alerts,
                    ClanBank bank, ClanInsuranceStore insuranceStore,
                    TypedConfig<PillageConfig> pillageConfig) {
        this.bank = bank;
        this.clans = clans;
        this.clanManager = clanManager;
        this.pillageHandler = pillageHandler;
        this.damageLogManager = damageLogManager;
        this.offlineMessagesHandler = offlineMessagesHandler;
        this.alerts = alerts;
        this.insuranceStore = insuranceStore;
        this.pillageConfig = pillageConfig;
    }

    @UpdateEvent(delay = 5000)
    public void checkActivePillages() {
        if (pillageHandler.getActivePillages().isEmpty()) return;

        pillageHandler.getActivePillages().forEach(pillage -> {
            if (pillage.getPillageFinishTime() - System.currentTimeMillis() <= 0) {
                UtilServer.runTaskLater(clans, () -> UtilServer.callEvent(new PillageEndEvent(pillage)), 1);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPillageStart(PillageStartEvent event) {
        // The Clans service started it and ended the enmity, and on a networked server its announcement has usually
        // made this server track the pillage already
        Pillage pillage = event.getPillage();
        pillageHandler.startPillage(pillage);

        Clan pillaged = (Clan) pillage.getPillaged();
        Clan pillager = (Clan) pillage.getPillager();

        pillager.getEnemies().removeIf(enemy -> enemy.getClan().equals(pillaged));
        pillaged.getEnemies().removeIf(enemy -> enemy.getClan().equals(pillager));

        int amountEarnedFromBank = (int) (pillaged.getBalance() * 0.50);
        if(amountEarnedFromBank > 0) {
            bank.move(bank.account(pillaged), bank.account(pillager), amountEarnedFromBank, "clan.pillage")
                    .thenAccept(receipt -> {
                        if (!receipt.isPosted()) {
                            log.warn("{} could not take ${} from {}'s bank: {}", pillager.getName(), amountEarnedFromBank,
                                    pillaged.getName(), receipt.getStatus()).submit();
                            return;
                        }
                        pillager.messageClan("clans.pillage.bank-deposited", new Object[]{
                                Component.text("$" + UtilFormat.formatNumber(amountEarnedFromBank), NamedTextColor.GREEN)
                        }, null, true);
                        pillaged.messageClan("clans.pillage.bank-taken", new Object[]{
                                Component.text("$" + UtilFormat.formatNumber(amountEarnedFromBank), NamedTextColor.RED)
                        }, null, true);
                    });
        }

        pillaged.putProperty(ClanProperty.NO_DOMINANCE_COOLDOWN, (System.currentTimeMillis() + (3_600_000L * pillageConfig.get().getNoDominanceCooldownHours())));


        log.info("{} ({}) started a pillage against {} ({})", pillager.getName(), pillager.getId(), pillaged.getName(), pillaged.getId())
                .setAction("CLAN_PILLAGE").addClanContext(pillager).addClanContext(pillaged, true).submit();
        UtilMessage.broadcast("clans.prefix", "clans.pillage.started",
                Component.text(pillager.getName(), NamedTextColor.RED),
                Component.text(pillaged.getName(), NamedTextColor.RED));
        Bukkit.getOnlinePlayers().forEach(player -> UtilSound.playSound(player, Sound.ITEM_GOAT_HORN_SOUND_1, 1f, 0.8f, true));

        final Component started = UtilMessage.getPrefix(Translations.component("clans.prefix"))
                .append(Translations.component("clans.pillage.started",
                        Component.text(pillager.getName(), NamedTextColor.RED),
                        Component.text(pillaged.getName(), NamedTextColor.RED)));
        final net.kyori.adventure.sound.Sound horn = net.kyori.adventure.sound.Sound.sound(Sound.ITEM_GOAT_HORN_SOUND_1,
                net.kyori.adventure.sound.Sound.Source.MASTER, 1f, 0.8f);
        alerts.alertElsewhere(pillaged.getId(), started, horn);
        alerts.alertElsewhere(pillager.getId(), started, horn);

        pillaged.getMembers().forEach(clanMember -> offlineMessagesHandler.sendOfflineMessage(clanMember.getUuid(),
                OfflineMessage.Action.CLAN_PILLAGE,
                "Your clan <aqua>%s</aqua> was pillaged by <red>%s</red>.",
                pillaged.getName(), pillager.getName()));

        // Grant points
        int pointsGained = Math.max(1, pillaged.getSquadCount() - pillager.getSquadCount());
        pillager.saveProperty(ClanProperty.POINTS.name(), pillager.getPoints() + pointsGained);
        pillager.messageClan("clans.pillage.earned-points", new Object[]{Component.text(pointsGained, NamedTextColor.GREEN)}, null, true);

        // Deduct points
        pillaged.saveProperty(ClanProperty.POINTS.name(), Math.max(0, pillaged.getPoints() - pointsGained));
        pillaged.messageClan("clans.pillage.lost-points", new Object[]{Component.text(pointsGained, NamedTextColor.RED)}, null, true);
    }

    /** What each server does for its own players and tasks, so it runs here however the pillage reached this server. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPillageTracked(PillageTrackedEvent event) {
        final Clan pillaged = (Clan) event.getPillage().getPillaged();
        if (pillaged.getTntRecoveryRunnable() != null) {
            pillaged.getTntRecoveryRunnable().cancel();
            pillaged.setTntRecoveryRunnable(null);
        }
        pillaged.getMembers().forEach(clanMember -> {
            final Player memberPlayer = clanMember.getPlayer();
            if (memberPlayer != null) {
                memberPlayer.closeInventory();
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPillageEnd(PillageEndEvent event) {
        pillageHandler.endPillage(event.getPillage());
        Clan clan = (Clan) event.getPillage().getPillaged();

        clan.messageClan("clans.pillage.regen-notification", null, null, true);

        // Every server ends the pillage, and the one holding the clan's world puts its blocks back
        if (clan.getInsurance().stream().noneMatch(insurance -> insurance.getBlockLocation().isWorldLoaded())) {
            return;
        }
        UtilServer.runTaskLater(clans, () -> {
            List<Insurance> insuranceList = clan.getInsurance();
            insuranceList.sort(Collections.reverseOrder());
            clanManager.getInsuranceQueue().addAll(insuranceList);
            insuranceStore.deleteInsuranceForClan(clan);
            clan.getInsurance().clear();
        }, 20 * 60 * 2L);
    }

    @UpdateEvent(delay = 30000)
    public void notifyPillageDuration() {
        if (pillageHandler.getActivePillages().isEmpty()) return;

        pillageHandler.getActivePillages().forEach(this::notifyPillageTime);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player killed = event.getPlayer();
        DamageLog lastDamaged = damageLogManager.getLastDamager(killed);
        if (lastDamaged == null) return;
        if (!(lastDamaged.getDamager() instanceof Player killer)) return;

        Optional<Clan> killedClanOptional = clanManager.getClanByPlayer(killed);
        if (killedClanOptional.isEmpty()) {
            return;
        }

        Optional<Clan> killerClanOptional = clanManager.getClanByPlayer(killer);
        if (killerClanOptional.isEmpty()) {
            return;
        }

        Clan killerClan = killerClanOptional.get();
        Clan killedClan = killedClanOptional.get();

        Pillage pillage = pillageHandler.getActivePillages().stream()
                .filter(p -> p.getPillaged().equals(killerClan) && p.getPillager().equals(killedClan))
                .findFirst().orElse(null);

        if (pillage != null && pillageConfig.get().getTimeRemovedOnKill() > 0) {
            pillage.setPillageFinishTime(pillage.getPillageFinishTime() - (pillageConfig.get().getTimeRemovedOnKill() * 1000L));

            killerClan.messageClan("clans.pillage.kill-reduced-attacker", new Object[]{Component.text(pillageConfig.get().getTimeRemovedOnKill(), NamedTextColor.GREEN)}, null, true);
            killedClan.messageClan("clans.pillage.kill-reduced-defender", new Object[]{Component.text(pillageConfig.get().getTimeRemovedOnKill(), NamedTextColor.GREEN)}, null, true);
            notifyPillageTime(pillage);
            checkActivePillages();
        }

    }

    @EventHandler
    public void onTeleportCore(ClanCoreTeleportEvent event) {
        Clan clan = clanManager.getClanByPlayer(event.getPlayer()).orElse(null);
        if(clan == null) {
            return;
        }

        if(clanManager.getPillageHandler().isBeingPillaged(clan) && clan.getCore().isDead()) {
            UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.pillage.core-destroyed");
            event.setCancelled(true);
        }
    }

    private void notifyPillageTime(Pillage pillage) {
        if (pillage.getPillageFinishTime() > System.currentTimeMillis()) {
            String minutesRemaining = df.format((double) (pillage.getPillageFinishTime() - System.currentTimeMillis()) / 60000);
            pillage.getPillaged().messageClan("clans.pillage.time-remaining-self", new Object[]{Component.text(minutesRemaining, NamedTextColor.GREEN)}, null, true);
            pillage.getPillager().messageClan("clans.pillage.time-remaining-other", new Object[]{Component.text(pillage.getPillaged().getName(), NamedTextColor.RED), Component.text(minutesRemaining, NamedTextColor.GREEN)}, null, true);
        }
    }

    @EventHandler
    public void onDropLoot(PlayerDropItemEvent event) {
        if (event.getPlayer().getOpenInventory().getType() == InventoryType.CRAFTING) return;

        Optional<Clan> plyerClanOptional = clanManager.getClanByPlayer(event.getPlayer());
        if (plyerClanOptional.isEmpty()) return;

        Optional<Clan> locationClanOptional = clanManager.getClanByLocation(event.getPlayer().getLocation());
        if (locationClanOptional.isEmpty()) return;

        Clan playerClan = plyerClanOptional.get();
        Clan locationClan = locationClanOptional.get();

        if (pillageHandler.isPillaging(playerClan, locationClan)) {
            UtilMessage.message(event.getPlayer(), "clans.prefix", "clans.pillage.drop-loot-denied");
            event.setCancelled(true);
        }
    }
}
