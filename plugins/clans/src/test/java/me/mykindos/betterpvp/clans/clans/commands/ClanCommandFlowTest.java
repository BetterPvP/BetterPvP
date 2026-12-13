package me.mykindos.betterpvp.clans.clans.commands;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.leaderboard.ClanLeaderboard;
import me.mykindos.betterpvp.clans.clans.listeners.ClaimsFeature;
import me.mykindos.betterpvp.clans.clans.listeners.ClanLifecycleFeature;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@code /clan} typed by players on a single server, through Clans' real commands and clan listeners down to the
 * clans this server holds and Postgres.
 */
class ClanCommandFlowTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private CommandManager commands;
    private ClanManager manager;
    private PlayerMock leader;
    private PlayerMock recruit;

    @BeforeEach
    void setUp() {
        // Claiming places the clan core, which looks for a passable spot
        MockBukkitGaps.fillBlockPassable();
        commands = MenuProbe.build(CommandManager.class);
        final CooldownManager cooldowns = mock(CooldownManager.class);
        when(cooldowns.use(any(), anyString(), anyDouble(), anyBoolean())).thenReturn(true);
        final IFilterService filter = mock(IFilterService.class);
        when(filter.isFiltered(anyString())).thenReturn(CompletableFuture.completedFuture(false));
        // Registered by the clan leaderboard feature, which runs wherever clans can be made
        final LeaderboardManager leaderboards = mock(LeaderboardManager.class);
        doReturn(Optional.of(mock(ClanLeaderboard.class))).when(leaderboards).getObject("Clans");
        harness = ClansHarness.boot(ClansHarness.builder()
                        .service(LeaderboardManager.class, leaderboards)
                        .service(RoleGate.class, new RoleGate(ServerRole.ALL))
                        .service(CommandManager.class, commands)
                        .service(InviteHandler.class, MenuProbe.build(InviteHandler.class))
                        .service(CooldownManager.class, cooldowns)
                        .service(IFilterService.class, filter),
                ClanCommandsFeature.class, ClanLifecycleFeature.class, ClaimsFeature.class);
        manager = harness.getComponent().clanManager();
        leader = harness.join("Leader");
        recruit = harness.join("Recruit");
        drain(leader);
        drain(recruit);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aPlayerCreatesAClanAndLeadsIt() {
        clan(leader, "create", "Wolves");

        final Clan wolves = manager.getClanByName("Wolves").orElseThrow();
        assertEquals(ClanMember.MemberRank.LEADER, wolves.getMember(leader.getUniqueId()).getRank());
        assertEquals(wolves, manager.getClanByPlayer(leader).orElseThrow());
        assertEquals(List.of(wolves.getId()), harness.getComponent().clanRepository().getIds());
        assertTrue(told(leader, "clans.command.clan.create.success"));
    }

    @Test
    void aBadNameIsRefusedBeforeAnythingIsMade() {
        clan(leader, "create");
        assertTrue(told(leader, "clans.command.clan.create.no-args"));
        clan(leader, "create", "ab");
        assertTrue(told(leader, "clans.command.clan.create.too-short"));
        clan(leader, "create", "averyveryverylongclanname");
        assertTrue(told(leader, "clans.command.clan.create.too-long"));
        clan(leader, "create", "bad-name");
        assertTrue(told(leader, "clans.command.clan.create.invalid-chars"));
        clan(leader, "create", "invite");
        assertTrue(told(leader, "clans.command.clan.create.invalid-name"), "A sub-command's name");

        assertTrue(manager.getObjects().isEmpty());
    }

    @Test
    void aTakenNameOrASecondClanIsRefused() {
        clan(leader, "create", "Wolves");
        drain(leader);

        clan(leader, "create", "Bears");
        assertTrue(told(leader, "clans.command.clan.create.already-in-clan"));
        clan(recruit, "create", "wolves");
        assertTrue(told(recruit, "clans.command.clan.create.already-exists"));
        assertEquals(1, manager.getObjects().size());
    }

    @Test
    void anInvitedPlayerJoinsAsARecruitAndAnUninvitedOneIsTurnedAway() {
        final Clan wolves = created(leader, "Wolves");

        clan(recruit, "join", "Wolves");
        assertTrue(told(recruit, "clans.command.clan.join.not-invited"));
        assertTrue(manager.getClanByPlayer(recruit).isEmpty());

        clan(leader, "invite", "Recruit");
        clan(recruit, "join", "Wolves");

        assertEquals(ClanMember.MemberRank.RECRUIT, wolves.getMember(recruit.getUniqueId()).getRank());
        assertEquals(2, harness.getComponent().clanMemberStore().getMembers(wolves.getId()).size());
    }

    @Test
    void onlyAnAdminMayPromoteAndNotThemselves() {
        created(leader, "Wolves");
        clan(leader, "invite", "Recruit");
        clan(recruit, "join", "Wolves");
        drain(leader);
        drain(recruit);

        clan(leader, "promote");
        assertTrue(told(leader, "clans.command.clan.promote.no-args"));
        clan(leader, "promote", "Leader");
        assertTrue(told(leader, "clans.command.clan.promote.self"));
        clan(recruit, "promote", "Leader");
        assertTrue(told(recruit, "clans.command.clan.promote.no-permission"));
        clan(leader, "invite", "Recruit");
        assertTrue(told(leader, "clans.command.clan.invite.already-in-clan"));
    }

    @Test
    void aMemberIsPromotedDemotedAndKicked() {
        final Clan wolves = created(leader, "Wolves");
        clan(leader, "invite", "Recruit");
        clan(recruit, "join", "Wolves");

        // Promotions, demotions and kicks find the member by name off the main thread first
        clan(leader, "promote", "Recruit");
        harness.await(() -> wolves.getMember(recruit.getUniqueId()).getRank() == ClanMember.MemberRank.MEMBER);
        clan(leader, "demote", "Recruit");
        harness.await(() -> wolves.getMember(recruit.getUniqueId()).getRank() == ClanMember.MemberRank.RECRUIT);
        clan(leader, "promote", "Nobody");
        harness.await(() -> told(leader, "clans.command.clan.promote.not-found"));

        clan(leader, "kick", "Recruit");
        harness.await(() -> wolves.getMemberByUUID(recruit.getUniqueId()).isEmpty());
        assertTrue(manager.getClanByPlayer(recruit).isEmpty());
        assertEquals(1, harness.getComponent().clanMemberStore().getMembers(wolves.getId()).size());
    }

    @Test
    void twoClansAllyOnlyWhenBothAskAndCanBecomeEnemiesInstead() {
        final Clan wolves = created(leader, "Wolves");
        final Clan bears = created(recruit, "Bears");

        clan(leader, "ally", "Bears");
        assertFalse(wolves.isAllied(bears), "A request alone is not an alliance");
        clan(recruit, "ally", "Wolves");
        assertTrue(wolves.isAllied(bears));
        assertTrue(bears.isAllied(wolves));

        clan(leader, "enemy", "Bears");
        assertTrue(told(leader, "clans.command.clan.enemy.allied"));

        final PlayerMock third = harness.join("Third");
        final Clan crows = created(third, "Crows");
        clan(leader, "enemy", "Crows");
        assertTrue(wolves.isEnemy(crows));
        assertTrue(crows.isEnemy(wolves));
    }

    @Test
    void aLeaderClaimsTheChunkTheyStandInAndOnlyLandNextToIt() {
        final Clan wolves = created(leader, "Wolves");
        final World world = leader.getWorld();
        leader.teleport(new Location(world, 40, 64, 40));

        clan(leader, "claim");
        assertEquals(1, wolves.getTerritory().size());
        assertEquals(wolves, manager.getClanByChunk(world.getChunkAt(2, 2)).orElseThrow());
        assertEquals(1, harness.getComponent().clanTerritoryStore().getTerritoryChunks(wolves.getId()).size());

        clan(leader, "claim");
        assertTrue(told(leader, "clans.command.clan.claim.already-owned"));

        leader.teleport(new Location(world, 200, 64, 200));
        clan(leader, "claim");
        assertTrue(told(leader, "clans.command.clan.claim.not-adjacent-own"));
        assertEquals(1, wolves.getTerritory().size());

        clan(leader, "unclaim");
        assertTrue(told(leader, "clans.command.clan.unclaim.not-claimed"));
        leader.teleport(new Location(world, 40, 64, 40));
        clan(leader, "unclaim");
        assertTrue(wolves.getTerritory().isEmpty());
        assertTrue(manager.getClanByChunk(world.getChunkAt(2, 2)).isEmpty());
        assertTrue(harness.getComponent().clanTerritoryStore().getTerritoryChunks(wolves.getId()).isEmpty());
    }

    @Test
    void anotherClansLandIsTakenBackOnlyWhenTheyHoldMoreThanTheirMembersAllow() {
        final Clan wolves = created(leader, "Wolves");
        final World world = leader.getWorld();
        for (int x = 0; x < 3; x++) {
            leader.teleport(new Location(world, 40 + 16 * x, 64, 40));
            clan(leader, "claim");
        }
        created(recruit, "Crows");
        // The far end of the Wolves' row, so taking it splits nothing
        recruit.teleport(new Location(world, 72, 64, 40));

        clan(recruit, "unclaim");
        assertTrue(told(recruit, "clans.command.clan.unclaim.not-enough-members"));
        assertEquals(wolves, manager.getClanByChunk(world.getChunkAt(4, 2)).orElseThrow());

        // A lone leader may now hold one claim, so the Wolves hold two too many
        harness.getPlugin().getConfig("config").set("clans.claims.baseAmountOfClaims", 0);
        harness.getPlugin().getReloadables().forEach(Reloadable::reload);
        clan(recruit, "unclaim");

        assertTrue(manager.getClanByChunk(world.getChunkAt(4, 2)).isEmpty());
        assertEquals(2, wolves.getTerritory().size());
    }

    @Test
    void aRecruitCannotGiveUpTheirClansLand() {
        final Clan wolves = created(leader, "Wolves");
        leader.teleport(new Location(leader.getWorld(), 40, 64, 40));
        clan(leader, "claim");
        clan(leader, "invite", recruit.getName());
        clan(recruit, "join", "Wolves");
        recruit.teleport(new Location(leader.getWorld(), 40, 64, 40));
        drain(recruit);

        clan(recruit, "unclaim");

        assertEquals(1, wolves.getTerritory().size());
    }

    @Test
    void theClanListNamesEveryClanAndHelpNamesTheCommands() {
        created(leader, "Wolves");
        created(recruit, "Bears");

        clan(leader, "list");
        final String listed = plain(drain(leader));
        assertTrue(listed.contains("Wolves") && listed.contains("Bears"), listed);

        clan(leader, "help");
        final String help = plain(drain(leader));
        assertTrue(help.contains("/c create") && help.contains("/c claim"), help);
    }

    private Clan created(PlayerMock player, String name) {
        clan(player, "create", name);
        drain(player);
        return manager.getClanByName(name).orElseThrow();
    }

    /** Runs {@code /clan <args>} as {@code player}, the way the command listener does. */
    private void clan(PlayerMock player, String... args) {
        final ICommand command = commands.getCommand("clan", args).orElseThrow();
        command.execute(player, harness.client(player), commands.argumentsFor("clan", args, command));
        harness.tick();
        harness.tick();
    }

    private static boolean told(PlayerMock player, String key) {
        return drain(player).stream().anyMatch(message -> mentions(message, key));
    }

    private static List<Component> drain(PlayerMock player) {
        final List<Component> lines = new ArrayList<>();
        Component next;
        while ((next = player.nextComponentMessage()) != null) {
            lines.add(next);
        }
        return lines;
    }

    /** Every message's literal text, joined, including text inside translation arguments. */
    private static String plain(List<Component> messages) {
        final StringBuilder text = new StringBuilder();
        messages.forEach(message -> appendText(message, text));
        return text.toString();
    }

    private static void appendText(Component component, StringBuilder text) {
        if (component instanceof TextComponent literal) {
            text.append(literal.content());
        }
        if (component instanceof TranslatableComponent translatable) {
            translatable.arguments().forEach(argument -> appendText(argument.asComponent(), text));
        }
        component.children().forEach(child -> appendText(child, text));
    }

    private static boolean mentions(Component component, String key) {
        if (component instanceof TranslatableComponent translatable && (translatable.key().equals(key)
                || translatable.arguments().stream().map(TranslationArgument::asComponent)
                .anyMatch(argument -> mentions(argument, key)))) {
            return true;
        }
        return component.children().stream().anyMatch(child -> mentions(child, key));
    }

}
