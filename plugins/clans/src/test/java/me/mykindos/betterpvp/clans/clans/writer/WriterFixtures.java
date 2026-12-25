package me.mykindos.betterpvp.clans.clans.writer;

import jakarta.inject.Provider;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanInsuranceStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanPillageStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import org.jetbrains.annotations.NotNull;

import static org.mockito.Mockito.mock;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class WriterFixtures {

    private WriterFixtures() {
    }

    public static @NotNull ServiceClanBank serviceClanBank(@NotNull Clans clans, @NotNull Ledger ledger,
                                                           @NotNull ClanManager clanManager) {
        final ServiceClanBank bank = new ServiceClanBank(clans, ledger, clanManager);
        bank.start();
        return bank;
    }

    public static @NotNull ClanChangeFeed clanChangeFeed(@NotNull Clans clans, @NotNull ClanManager clanManager,
                                                         @NotNull ClanRepository repository,
                                                         @NotNull Provider<CampPermissions> campPermissions,
                                                         @NotNull Provider<ClanBank> bank) {
        return clanChangeFeed(clans, clanManager, repository, mock(ClanMemberStore.class),
                mock(ClanRelationStore.class), mock(ClanTerritoryStore.class), mock(ClanInsuranceStore.class),
                mock(ClanPillageStore.class), campPermissions, bank);
    }

    public static @NotNull ClanChangeFeed clanChangeFeed(@NotNull Clans clans, @NotNull ClanManager clanManager,
                                                         @NotNull ClanRepository repository,
                                                         @NotNull ClanMemberStore members,
                                                         @NotNull ClanRelationStore relations,
                                                         @NotNull ClanTerritoryStore territories,
                                                         @NotNull ClanInsuranceStore insurance,
                                                         @NotNull ClanPillageStore pillages,
                                                         @NotNull Provider<CampPermissions> campPermissions,
                                                         @NotNull Provider<ClanBank> bank) {
        return new ClanChangeFeed(clans, clanManager, repository, members, relations, territories, insurance, pillages,
                campPermissions, bank);
    }

    public static @NotNull ServiceClanWriter serviceClanWriter(@NotNull Clans clans, @NotNull MessageBus bus,
                                                               @NotNull ClanChangeFeed feed,
                                                               @NotNull ClanRepository repository) {
        return serviceClanWriter(clans, bus, feed, repository, mock(ClanEventStore.class));
    }

    public static @NotNull ServiceClanWriter serviceClanWriter(@NotNull Clans clans, @NotNull MessageBus bus,
                                                               @NotNull ClanChangeFeed feed,
                                                               @NotNull ClanRepository repository,
                                                               @NotNull ClanEventStore events) {
        final ServiceClanWriter writer = new ServiceClanWriter(clans, bus, feed, repository, events);
        writer.start();
        return writer;
    }

    /** The writer of a network of one server, over the component's own stores. */
    public static @NotNull LocalClanWriter localClanWriter(@NotNull ClansComponent component) {
        return new LocalClanWriter(component.clanRepository(), component.clanMemberStore(),
                component.clanRelationStore(), component.clanTerritoryStore(), component.clanPillageStore(),
                component::campPermissions, component.pillageHandler(), component.clanEventStore());
    }

}
