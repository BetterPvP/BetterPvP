package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.clans.core.events.ClanCoreDestroyedEvent;
import me.mykindos.betterpvp.clans.clans.core.menu.CoreMenu;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.core.vault.restriction.ClanVaultRestrictions;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageEndEvent;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageStartEvent;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageTrackedEvent;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Singleton
@CustomLog
public class ClanCoreCrystalListener extends ClanListener implements Listener {

    private final TypedConfig<CoreCrystalConfig> coreCrystalConfig;

    private final ItemFactory itemFactory;
    private final ClanInventories clanInventories;
    private final ClanVaultRestrictions clanVaultRestrictions;
    private final ItemTrail itemTrail;
    private final ClanWriter writer;

    @Inject
    ClanCoreCrystalListener(final ClanManager clanManager, final ClientManager clientManager, ItemFactory itemFactory,
                            ItemTrail itemTrail,
                            TypedConfig<CoreCrystalConfig> coreCrystalConfig, ClanInventories clanInventories,
                            ClanVaultRestrictions clanVaultRestrictions, ClanWriter writer) {
        super(clanManager, clientManager);
        this.itemFactory = itemFactory;
        this.clanInventories = clanInventories;
        this.clanVaultRestrictions = clanVaultRestrictions;
        this.itemTrail = itemTrail;
        this.coreCrystalConfig = coreCrystalConfig;
        this.writer = writer;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(final DamageEvent event) {
        if (!coreCrystalConfig.get().isEnabled()) {
            return;
        }

        final PersistentDataContainer pdc = event.getDamagee().getPersistentDataContainer();
        if (!pdc.has(ClansNamespacedKeys.CLAN_CORE)) {
            return;
        }

        final Long clanId = Objects.requireNonNull(pdc.get(ClansNamespacedKeys.CLAN, PersistentDataType.LONG));
        final Clan clan = this.clanManager.getClanById(clanId).orElseThrow();
        final ClanCore core = clan.getCore();
        final LivingEntity damagerEnt = event.getDamager();
        if (core.isDead() || !(damagerEnt instanceof final Player damager)) {
            return;
        }

        final Clan other = this.clanManager.getClanByPlayer(damager).orElse(null);
        if (!this.clanManager.getPillageHandler().isPillaging(other, clan)) {
            return;
        }

        core.setHealth(core.getHealth() - event.getDamage());
        clientManager.incrementStat(damager, ClientStat.CLANS_CORE_DAMAGE, event.getDamage());
        event.setDamage(-1); // Cancel damage application so we still get damage delay
        new SoundEffect(Sound.BLOCK_ANVIL_PLACE, 2f, 0.2f).play(event.getDamagee().getLocation());
        new SoundEffect(Sound.ENTITY_ALLAY_HURT, 1.6f, 0.4f).play(event.getDamagee().getLocation());
        new SoundEffect(Sound.ENTITY_ALLAY_HURT, 0.4f, 0.4f).play(event.getDamagee().getLocation());

        if (core.isDead()) {
            final SoundEffect sound = new SoundEffect(Sound.ENTITY_WITHER_DEATH, 2f, 0.8f);
            final List<String> clanNames = new ArrayList<>();
            for (final Pillage pillage : this.clanManager.getPillageHandler().getPillagesOn(clan)) {
                pillage.getPillager().messageClan("clans.core.destroyed-enemy", new Object[]{
                        Component.text(clan.getName(), NamedTextColor.RED),
                        Translations.component("clans.core.full-access").color(NamedTextColor.GREEN)
                                .decorate(TextDecoration.BOLD)
                }, null, true);
                clanNames.add(pillage.getPillager().getName());
                for (final Player player : pillage.getPillager().getMembersAsPlayers()) {
                    sound.play(player);
                }
            }

            final String names = String.join(", ", clanNames);
            clan.messageClan("clans.core.destroyed-own", new Object[]{
                    Translations.component("clans.core.own-destroyed").color(NamedTextColor.RED),
                    Translations.component("clans.core.full-access-for", Component.text(names))
                            .color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD)
            }, null, true);
            for (final Player player : clan.getMembersAsPlayers()) {
                sound.play(player);
            }
            core.despawnCrystal();
            log.info("{} ({}) of {} ({}) destroyed {}'s ({}) clan core",
                    damager, damager.getUniqueId(), other, other != null ? other.getId() : null, clan, clan.getId()).submit();
            writer.record(ClanEventEntry.of(ClanEventType.CORE_DESTROY, clan, damager.getUniqueId())
                    .toward(Objects.requireNonNull(other)).build());
            UtilServer.callEvent(new ClanCoreDestroyedEvent(clan));
            clan.getMembers().stream()
                    .map(clanMember -> clientManager.search().offline(clanMember.getUuid()))
                    .forEach(future -> future.thenAccept(
                            clientOptional ->
                                    clientOptional.ifPresent(client -> client.getStatContainer().incrementStat(ClientStat.CLANS_CORE_DESTROYED, 1))
                    ));

            Objects.requireNonNull(other).getMembers().stream()
                    .map(clanMember -> clientManager.search().offline(clanMember.getUuid()))
                    .forEach(future -> future.thenAccept(
                            clientOptional ->
                                    clientOptional.ifPresent(client -> client.getStatContainer().incrementStat(ClientStat.CLANS_DESTROY_CORE, 1))
                    ));
            return;
        }

        core.updateHealthBar();
    }

    @EventHandler
    public void onInteractEntity(final PlayerInteractEntityEvent event) {
        if (!coreCrystalConfig.get().isEnabled() || event.getHand().equals(EquipmentSlot.OFF_HAND)) {
            return;
        }

        final PersistentDataContainer pdc = event.getRightClicked().getPersistentDataContainer();
        if (!pdc.has(ClansNamespacedKeys.CLAN_CORE)) {
            return;
        }

        event.setCancelled(true);
        final Long clanId = Objects.requireNonNull(pdc.get(ClansNamespacedKeys.CLAN, PersistentDataType.LONG));
        final Clan clan = this.clanManager.getClanById(clanId).orElseThrow();
        if (this.clanManager.getClanByPlayer(event.getPlayer()).orElse(null) != clan) {
            UtilMessage.message(event.getPlayer(), "core.prefix.clans", "clans.world.core-use-denied");
            return;
        }

        new CoreMenu(clan, event.getPlayer(), itemFactory, itemTrail, clientManager, clanInventories, clanVaultRestrictions).show(event.getPlayer());
    }

    @EventHandler
    public void onEntityExplode(final EntityExplodeEvent event) {
        if (!coreCrystalConfig.get().isEnabled() || !event.getEntity().getPersistentDataContainer().has(ClansNamespacedKeys.CLAN_CORE)) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler
    public void onPillageTracked(final PillageTrackedEvent event) {
        arm(event.getPillage());
    }

    /**
     * Gives the pillaged clan's core its full health and its crystal, on the server that holds the core's world. A
     * core another clan is already pillaging, or one armed already, is left as it is.
     */
    private void arm(final Pillage pillage) {
        if (!coreCrystalConfig.get().isEnabled()) {
            return;
        }

        final Clan pillaged = (Clan) pillage.getPillaged();
        final ClanCore core = pillaged.getCore();
        if (!core.isSet() || !core.getPosition().isWorldLoaded()) {
            return;
        }
        final boolean armed = core.getCrystal() != null && core.getCrystal().isValid();
        final boolean pillagedByAnother = this.clanManager.getPillageHandler().getPillagesOn(pillaged).stream()
                .anyMatch(other -> !other.getPillager().equals(pillage.getPillager()));
        if (armed || pillagedByAnother) {
            return;
        }
        core.setMaxHealth(coreCrystalConfig.get().getHealth());
        core.setHealth(coreCrystalConfig.get().getHealth());
        core.spawnCrystal(true);
    }

    @EventHandler
    public void onPillageEnd(final PillageEndEvent event) {
        if (!coreCrystalConfig.get().isEnabled()) {
            return;
        }

        final Clan pillaged = (Clan) event.getPillage().getPillaged();
        final ClanCore core = pillaged.getCore();
        if (core.isSet() && this.clanManager.getPillageHandler().getPillagesOn(pillaged).size() == 1) {
            core.setHealth(coreCrystalConfig.get().getHealth()); // set health back to full when last pillage ends
            core.despawnCrystal();
        }
    }

}
