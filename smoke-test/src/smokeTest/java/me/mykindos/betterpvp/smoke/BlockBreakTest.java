package me.mykindos.betterpvp.smoke;

import org.cloudburstmc.math.vector.Vector3i;
import org.geysermc.mcprotocollib.protocol.data.game.entity.object.Direction;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.PlayerAction;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundBlockChangedAckPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundPlayerActionPacket;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins how Core's block-break framework answers real dig packets, before BlockBreakProgressServiceImpl is split
 * (CLANS-121). Each test digs its own spot in the wilderness of the main world, standing next to the block.
 */
class BlockBreakTest {

    private static final int GROUND = -60;

    private static SmokeServer server;

    @BeforeAll
    static void boot() {
        server = SmokeServer.get();
    }

    @Test
    void dirtByHandTakesItsTimeAndThenBreaks() throws Exception {
        final Vector3i block = Vector3i.from(301, GROUND, 300);
        try (Bot bot = botNextTo(block, "survival")) {
            place(block, "dirt");

            dig(bot, PlayerAction.START_DIGGING, block, 1);
            Thread.sleep(250);
            assertTrue(is(block, "dirt"), "Dirt by hand takes about 15 ticks, so it is still there a quarter second in");

            awaitBlock(block, "air", Duration.ofSeconds(5));
            bot.awaitPacket(ClientboundBlockChangedAckPacket.class, ack -> ack.getSequence() >= 1, Duration.ofSeconds(5));
            bot.quit(Duration.ofSeconds(10));
        }
    }

    @Test
    void aTapLeavesTheBlockWhereItWas() throws Exception {
        final Vector3i block = Vector3i.from(311, GROUND, 300);
        try (Bot bot = botNextTo(block, "survival")) {
            place(block, "stone");

            dig(bot, PlayerAction.START_DIGGING, block, 1);
            Thread.sleep(100);
            dig(bot, PlayerAction.CANCEL_DIGGING, block, 2);
            Thread.sleep(2000);

            assertTrue(is(block, "stone"), "A released dig breaks nothing");
            bot.awaitPacket(ClientboundBlockChangedAckPacket.class, ack -> ack.getSequence() >= 2, Duration.ofSeconds(5));
            bot.quit(Duration.ofSeconds(10));
        }
    }

    @Test
    void aBlockWithNoHardnessBreaksAtOnce() throws Exception {
        final Vector3i block = Vector3i.from(321, GROUND, 300);
        try (Bot bot = botNextTo(block, "survival")) {
            place(block, "short_grass");

            dig(bot, PlayerAction.START_DIGGING, block, 1);

            awaitBlock(block, "air", Duration.ofSeconds(1));
            bot.quit(Duration.ofSeconds(10));
        }
    }

    @Test
    void creativeBreaksStoneAtOnce() throws Exception {
        final Vector3i block = Vector3i.from(331, GROUND, 300);
        try (Bot bot = botNextTo(block, "creative")) {
            place(block, "stone");

            dig(bot, PlayerAction.START_DIGGING, block, 1);

            awaitBlock(block, "air", Duration.ofSeconds(1));
            bot.quit(Duration.ofSeconds(10));
        }
    }

    @Test
    void adventureBreaksNothing() throws Exception {
        final Vector3i block = Vector3i.from(341, GROUND, 300);
        try (Bot bot = botNextTo(block, "adventure")) {
            place(block, "dirt");

            dig(bot, PlayerAction.START_DIGGING, block, 1);
            Thread.sleep(2000);

            assertTrue(is(block, "dirt"), "A player in adventure mode cannot dig");
            bot.quit(Duration.ofSeconds(10));
        }
    }

    /** A new player standing on the ground one block west of {@code block}, in {@code mode}. */
    private static Bot botNextTo(Vector3i block, String mode) throws Exception {
        final String name = Bot.randomName();
        final Bot bot = Bot.join(server, name, Duration.ofSeconds(60));
        final int seen = bot.teleports();
        final String reply = server.console("execute in minecraft:overworld run minecraft:teleport " + name + " "
                + (block.getX() - 1 + 0.5) + " " + block.getY() + " " + (block.getZ() + 0.5));
        assertTrue(reply.startsWith("Teleported"), "The console could not teleport " + name + ": " + reply);
        bot.awaitTeleport(seen, Duration.ofSeconds(10));
        // The console answers nothing when the player is already in that mode, so the mode is checked instead
        server.console("minecraft:gamemode " + mode + " " + name);
        assertTrue(server.console("execute if entity @a[name=" + name + ",gamemode=" + mode + "]")
                .startsWith("Test passed"), name + " is not in " + mode);
        // Let a position with onGround reach the server, since digging in the air is five times slower
        Thread.sleep(1500);
        return bot;
    }

    private static void dig(Bot bot, PlayerAction action, Vector3i block, int sequence) {
        bot.send(new ServerboundPlayerActionPacket(action, block, Direction.WEST, sequence));
    }

    private static void place(Vector3i block, String type) throws Exception {
        final String reply = server.console("execute in minecraft:overworld run minecraft:setblock "
                + block.getX() + " " + block.getY() + " " + block.getZ() + " minecraft:" + type);
        assertTrue(reply.contains("Changed the block") || is(block, type), "Could not place " + type + ": " + reply);
    }

    private static boolean is(Vector3i block, String type) throws Exception {
        return server.console("execute in minecraft:overworld if block " + block.getX() + " " + block.getY() + " "
                + block.getZ() + " minecraft:" + type).startsWith("Test passed");
    }

    private static void awaitBlock(Vector3i block, String type, Duration timeout) throws Exception {
        final long deadline = System.nanoTime() + timeout.toNanos();
        while (!is(block, type)) {
            if (System.nanoTime() > deadline) {
                throw new TimeoutException("The block at " + block + " never became " + type);
            }
            Thread.sleep(50);
        }
    }
}
