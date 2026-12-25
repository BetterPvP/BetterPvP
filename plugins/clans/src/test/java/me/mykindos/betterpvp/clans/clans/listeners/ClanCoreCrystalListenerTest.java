package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.core.vault.restriction.ClanVaultRestrictions;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import me.mykindos.betterpvp.clans.utilities.ClansNamespacedKeys;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClanCoreCrystalListenerTest {

    @BeforeEach
    void setUp() {
        // The crystal's sounds are looked up in the server's registries
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A pillager's hit that destroys a clan's core records it once, toward the pillaging clan")
    void aDestroyedCoreIsRecordedOnce() {
        final Clan wolves = clan(1, "Wolves");
        final Clan bears = clan(2, "Bears");
        final ClanCore core = mock(ClanCore.class);
        when(wolves.getCore()).thenReturn(core);
        // Alive before each hit, and dead after the second
        when(core.isDead()).thenReturn(false, false, false, true);

        final Player pillager = mock(Player.class);
        when(pillager.getUniqueId()).thenReturn(UUID.randomUUID());
        final ClanManager clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        when(clanManager.getClanById(1L)).thenReturn(Optional.of(wolves));
        when(clanManager.getClanByPlayer(pillager)).thenReturn(Optional.of(bears));
        when(clanManager.getPillageHandler().isPillaging(bears, wolves)).thenReturn(true);
        when(clanManager.getPillageHandler().getPillagesOn(wolves)).thenReturn(List.of());

        final ClanWriter writer = mock(ClanWriter.class);
        @SuppressWarnings("unchecked")
        final TypedConfig<CoreCrystalConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(CoreCrystalConfig.read(new ExtendedYamlConfiguration()));
        final ClanCoreCrystalListener listener = new ClanCoreCrystalListener(clanManager,
                mock(ClientManager.class, RETURNS_DEEP_STUBS), mock(ItemFactory.class), mock(ItemTrail.class), config,
                mock(ClanInventories.class), mock(ClanVaultRestrictions.class), writer);

        final DamageEvent hit = hit(pillager);
        listener.onDamage(hit);
        verify(writer, never()).record(any());

        listener.onDamage(hit);
        final ArgumentCaptor<ClanEventEntry> recorded = ArgumentCaptor.forClass(ClanEventEntry.class);
        verify(writer).record(recorded.capture());
        final ClanEventEntry destroyed = recorded.getValue();
        assertEquals(ClanEventType.CORE_DESTROY, destroyed.getType());
        assertEquals(1L, destroyed.getClan());
        assertEquals(pillager.getUniqueId(), destroyed.getActor());
        assertEquals(2L, destroyed.getTargetClan());
        assertEquals("Bears", destroyed.getTargetClanName());
    }

    private static Clan clan(long id, String name) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(id);
        when(clan.getName()).thenReturn(name);
        when(clan.getMembers()).thenReturn(List.of());
        when(clan.getMembersAsPlayers()).thenReturn(List.of());
        return clan;
    }

    /** A hit by {@code damager} on the crystal of clan 1. */
    private static DamageEvent hit(Player damager) {
        final PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(data.has(ClansNamespacedKeys.CLAN_CORE)).thenReturn(true);
        when(data.get(ClansNamespacedKeys.CLAN, PersistentDataType.LONG)).thenReturn(1L);
        final LivingEntity crystal = mock(LivingEntity.class, RETURNS_DEEP_STUBS);
        when(crystal.getPersistentDataContainer()).thenReturn(data);

        final DamageEvent hit = mock(DamageEvent.class);
        when(hit.getDamagee()).thenReturn(crystal);
        when(hit.getDamager()).thenReturn(damager);
        when(hit.getDamage()).thenReturn(100.0);
        return hit;
    }
}
