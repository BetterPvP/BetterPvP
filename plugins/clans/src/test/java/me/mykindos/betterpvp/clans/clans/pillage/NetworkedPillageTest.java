package me.mykindos.betterpvp.clans.clans.pillage;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.listeners.ClanCoreCrystalFeature;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageStartEvent;
import me.mykindos.betterpvp.clans.clans.pillage.events.PillageTrackedEvent;
import me.mykindos.betterpvp.clans.display.ClanDisplayFeature;
import me.mykindos.betterpvp.clans.protocol.ClanChange;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.clans.protocol.ClanReply;
import me.mykindos.betterpvp.clans.protocol.ClanTopics;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scoreboard.Team;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Pillages on a server that writes clans through the Clans service. There the service announces a change before it
 * answers the server that asked, so this server tracks a pillage it started before it hears that it started it, and
 * tracks pillages started elsewhere without hearing of their start at all.
 */
class NetworkedPillageTest {

    private static final double CORE_HEALTH = 200.0;

    private final ClansService service = new ClansService();
    private final List<PillageStartEvent> started = new CopyOnWriteArrayList<>();
    private final List<PillageTrackedEvent> tracked = new CopyOnWriteArrayList<>();
    private PluginHarness<Clans, ClansComponent> harness;
    private PillageHandler pillages;
    private PlayerMock raider;
    private PlayerMock defender;
    private Clan wolves;
    private Clan bears;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot(ClansHarness.builder()
                        .service(RoleGate.class, new RoleGate(ServerRole.CAMP))
                        .service(MessageBus.class, service),
                PillageFeature.class, ClanCoreCrystalFeature.class, ClanDisplayFeature.class);
        // Started as the clan writing feature does on a networked server, so it hears the service's changes
        harness.getComponent().clanWriter().start();
        pillages = harness.getComponent().pillageHandler();
        final var world = harness.getServer().addSimpleWorld("world");
        raider = harness.join("Raider");
        defender = harness.join("Defender");
        wolves = clan(1, "Wolves", raider);
        bears = clan(2, "Bears", defender);
        wolves.getEnemies().add(new ClanEnemy(bears, 99));
        bears.getEnemies().add(new ClanEnemy(wolves, 0));
        bears.getCore().setPosition(new Location(world, 8.5, 64, 8.5));
        sql("INSERT INTO clan_enemies (clan, enemy_clan, dominance) VALUES (1, 2, 99), (2, 1, 0)");
        // A mock listener, so no listener class of the tests sits in the pillage package
        harness.getServer().getPluginManager().registerEvent(PillageStartEvent.class, mock(Listener.class),
                EventPriority.MONITOR, (listener, event) -> {
                    // Every custom event shares one handler list
                    if (event instanceof PillageStartEvent start) {
                        started.add(start);
                    }
                    if (event instanceof PillageTrackedEvent track) {
                        tracked.add(track);
                    }
                },
                harness.getPlugin());
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aPillageThisServerStartsAfterHearingOfItStartsOnceAndArmsTheCore() {
        harness.getComponent().clanDominance().applyDominance(bears, wolves);

        final Asked asked = service.held();
        assertEquals(ClanOp.PILLAGE, asked.getMutation().getOp());
        storePillage(System.currentTimeMillis(), Long.parseLong(asked.getMutation().getValue()));
        service.announce(1, ClanOp.PILLAGE);
        harness.await(() -> pillages.isPillaging(wolves, bears));
        asked.answer(ClanReply.applied(1));
        harness.await(() -> !started.isEmpty());
        harness.tick();

        assertEquals(1, pillages.getActivePillages().size());
        assertEquals(1, tracked.size(), "What every server shows runs once on the server that started it too");
        assertSame(pillages.getPillage(wolves, bears).orElseThrow(), started.getFirst().getPillage(),
                "The start shows the bars of the pillage this server tracks, not a second set nobody updates");
        assertArmed(bears);
    }

    @Test
    void aPillageStartedOnAnotherServerArmsThePillagedCoreHere() {
        final long now = System.currentTimeMillis();
        storePillage(now, now + 600_000);

        service.announce(1, ClanOp.PILLAGE);
        harness.await(() -> pillages.isPillaging(wolves, bears));
        harness.tick();

        assertTrue(started.isEmpty(), "Only the server that started it runs the start");
        assertArmed(bears);
    }

    @Test
    void aPillageStartedOnAnotherServerRefreshesNametagsHere() {
        final long now = System.currentTimeMillis();
        storePillage(now, now + 600_000);

        service.announce(1, ClanOp.PILLAGE);
        harness.await(() -> pillages.isPillaging(wolves, bears));
        // Nametags are sent a couple of ticks after the change
        for (int i = 0; i < 5; i++) {
            harness.tick();
        }

        final Team bearsTeam = raider.getScoreboard().getTeam("Bears");
        assertNotNull(bearsTeam, "The raider sees the pillaged clan's tag");
        assertTrue(bearsTeam.hasEntry(defender.getName()));
    }

    @Test
    void aDestroyedCoreTellsBothClansWhoHasFullAccessInWords() {
        final long now = System.currentTimeMillis();
        storePillage(now, now + 600_000);
        service.announce(1, ClanOp.PILLAGE);
        harness.await(() -> pillages.isPillaging(wolves, bears));
        harness.tick();
        drain(raider);
        drain(defender);

        new DamageEvent(bears.getCore().getCrystal(), raider, null, mock(DamageSource.class), mock(DamageCause.class),
                CORE_HEALTH * 2).callEvent();

        assertTrue(bears.getCore().isDead());
        final String toRaider = String.join("\n", drain(raider));
        final String toDefender = String.join("\n", drain(defender));
        assertTrue(toRaider.contains("clans.core.full-access"), toRaider);
        assertTrue(toDefender.contains("clans.core.full-access-for"), toDefender);
        assertFalse(toRaider.contains("coreCrystalConfig") || toDefender.contains("coreCrystalConfig"));
    }

    private void assertArmed(Clan clan) {
        final EnderCrystal crystal = clan.getCore().getCrystal();
        assertNotNull(crystal, "The pillaged core has its crystal");
        assertTrue(crystal.isValid());
        assertEquals(CORE_HEALTH, clan.getCore().getHealth());
        assertFalse(clan.getCore().isDead());
    }

    /** The pillage as the service stores it, ending the two clans' enmity in the same transaction. */
    private void storePillage(long startedAt, long finishAt) {
        sql("DELETE FROM clan_enemies WHERE clan IN (1, 2)");
        sql("INSERT INTO clan_pillages (pillager, pillaged, started_at, finish_at) VALUES (1, 2, ?, ?)",
                startedAt, finishAt);
    }

    private Clan clan(long id, String name, PlayerMock member) {
        sql("INSERT INTO clans (id, realm, name) VALUES (?, 1, ?)", id, name);
        sql("INSERT INTO clan_members (clan, member, rank, realm) VALUES (?, ?, 'LEADER', 1)", id,
                member.getUniqueId().toString());
        final Clan clan = new Clan(id);
        clan.setName(name);
        clan.getMembers().add(new ClanMember(member.getUniqueId(), ClanMember.MemberRank.LEADER, member.getName()));
        member.setMetadata("clan", new FixedMetadataValue(harness.getPlugin(), id));
        harness.getComponent().clanManager().addObject(id, clan);
        return clan;
    }

    private void sql(String statement, Object... arguments) {
        harness.getServices().database().getDslContext().execute(statement, arguments);
    }

    /** Every message the player has been sent since the last call, as its text and translation keys. */
    private static List<String> drain(PlayerMock player) {
        final List<String> messages = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            final StringBuilder text = new StringBuilder();
            flatten(message, text);
            messages.add(text.toString());
        }
        return messages;
    }

    private static void flatten(Component component, StringBuilder text) {
        if (component instanceof TextComponent plain) {
            text.append(plain.content());
        }
        if (component instanceof TranslatableComponent translatable) {
            text.append('[').append(translatable.key()).append(']');
            translatable.arguments().stream().map(TranslationArgument::asComponent)
                    .forEach(argument -> flatten(argument, text));
        }
        component.children().forEach(child -> flatten(child, text));
    }

    /** A clan write the service has received but not answered yet. */
    private static final class Asked {

        private final ClanMutation mutation;
        private final BusMessage message;
        private final CompletableFuture<List<BusMessage>> reply = new CompletableFuture<>();

        private Asked(ClanMutation mutation, BusMessage message) {
            this.mutation = mutation;
            this.message = message;
        }

        ClanMutation getMutation() {
            return mutation;
        }

        void answer(ClanReply answer) {
            reply.complete(List.of(message.replyWith(answer.toPayload())));
        }
    }

    /**
     * The Clans service as a server sees it. It answers clan writes at once, except a pillage, which it holds until the
     * test has stored and announced it. Nothing else on the bus is answered.
     */
    private static final class ClansService implements MessageBus {

        private final Map<String, List<Consumer<BusMessage>>> subscribers = new ConcurrentHashMap<>();
        private final List<Asked> held = new CopyOnWriteArrayList<>();

        Asked held() {
            assertEquals(1, held.size(), "One pillage was asked for");
            return held.getFirst();
        }

        void announce(long sequence, ClanOp op) {
            publish(BusMessage.of(ClanTopics.CHANGED, new ClanChange(sequence, op, List.of(1L, 2L)).toPayload()));
        }

        @Override
        public void publish(@NotNull BusMessage message) {
            subscribers.getOrDefault(message.getTopic(), List.of()).forEach(handler -> handler.accept(message));
        }

        @Override
        public @NotNull CompletableFuture<List<BusMessage>> request(@NotNull BusMessage message,
                                                                    @NotNull Duration timeout) {
            if (!message.getTopic().equals(ClanTopics.MUTATE)) {
                return CompletableFuture.completedFuture(List.of());
            }
            final ClanMutation mutation = ClanMutation.fromPayload(message.getPayload());
            if (mutation.getOp() != ClanOp.PILLAGE) {
                return CompletableFuture.completedFuture(List.of(message.replyWith(ClanReply.applied(0).toPayload())));
            }
            final Asked asked = new Asked(mutation, message);
            held.add(asked);
            return asked.reply;
        }

        @Override
        public void subscribe(@NotNull String topic, @NotNull Consumer<BusMessage> handler) {
            subscribers.computeIfAbsent(topic, key -> new CopyOnWriteArrayList<>()).add(handler);
        }

        @Override
        public void answer(@NotNull String topic, @NotNull Function<BusMessage, Optional<BusMessage>> responder) {
        }

        @Override
        public boolean isAvailable() {
            return true;
        }
    }
}
