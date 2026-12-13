package me.mykindos.betterpvp.core.command.commands.qol;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.command.ICommand;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The admin quality-of-life commands: game modes, healing, teleports, centring and view distance.
 */
class QualityOfLifeCommandsTest {

    private ServerMock server;
    private World world;
    private PlayerMock admin;
    private PlayerMock other;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        admin = server.addPlayer("Admin");
        other = server.addPlayer("Other");
        admin.teleport(new Location(world, 10.7, 64.2, -3.4, 33, 12));
        other.teleport(new Location(world, 100, 70, 100));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Game mode sub-commands set each mode by name, letter or number, and the bare command says it's invalid")
    void gameModes() {
        final GamemodeCommand command = new GamemodeCommand();

        run(sub(command, "creative"));
        assertEquals(GameMode.CREATIVE, admin.getGameMode());
        run(sub(command, "s"));
        assertEquals(GameMode.SURVIVAL, admin.getGameMode());
        run(sub(command, "2"));
        assertEquals(GameMode.ADVENTURE, admin.getGameMode());
        run(sub(command, "sp"));
        assertEquals(GameMode.SPECTATOR, admin.getGameMode());

        run(command);
        assertEquals(List.of("core.command.gamemode.invalid"), keys(admin));
        assertTrue(command.getAliases().contains("gm"));
        assertEquals(4, command.getSubCommands().size());
    }

    @Test
    @DisplayName("Heal takes an optional player name")
    void healArguments() {
        // Healing itself reads the player's max health through server internals MockBukkit doesn't have
        final HealCommand command = new HealCommand();

        assertEquals("PLAYER", command.getArgumentType(1));
        assertEquals("NONE", command.getArgumentType(2));
    }

    @Test
    @DisplayName("Teleport moves the admin to a player, or one player to another")
    void teleport() {
        final TeleportCommand command = new TeleportCommand();
        final PlayerMock third = server.addPlayer("Third");
        third.teleport(new Location(world, -50, 80, -50));

        run(command, "Other");
        assertEquals(other.getLocation(), admin.getLocation());

        run(command, "Third", "Admin");
        assertEquals(admin.getLocation(), third.getLocation());

        final Location before = admin.getLocation();
        run(command, "Nobody");
        run(command, "a", "b", "c");
        assertEquals(before, admin.getLocation());
        assertTrue(command.getAliases().contains("tp"));
    }

    @Test
    @DisplayName("Teleport position takes three coordinates, relative ones included, and anything else shows usage")
    void teleportPosition() {
        final TeleportPositionCommand command = new TeleportPositionCommand();

        run(command, "1", "70", "2");
        assertEquals(1.0, admin.getLocation().getX());
        assertEquals(70.0, admin.getLocation().getY());

        run(command, "~5", "~", "~");
        assertEquals(6.0, admin.getLocation().getX());

        run(command, "1");
        assertEquals(List.of("core.command.teleportposition.success", "core.command.teleportposition.success",
                "core.command.teleportposition.usage"), keys(admin));
        assertEquals("POSITION_X", command.getArgumentType(1));
        assertEquals("POSITION_Z", command.getArgumentType(3));
        assertEquals("NONE", command.getArgumentType(4));
    }

    @Test
    @DisplayName("Teleport world moves the admin to a loaded world's spawn, and with no name shows usage")
    void teleportWorld() {
        final TeleportWorldCommand command = new TeleportWorldCommand();
        final World arena = server.addSimpleWorld("arena");

        run(command, "arena");
        assertSame(arena, admin.getWorld());

        run(command);
        assertEquals(List.of("core.command.teleportworld.usage"), keys(admin));
        assertEquals("WORLD", command.getArgumentType(1));
        assertEquals("NONE", command.getArgumentType(2));
    }

    @Test
    @DisplayName("Centring moves the admin to their block's centre at its floor, facing down or the direction named")
    void centreSelf() {
        final CenterSelfCommand command = new CenterSelfCommand();

        run(command);
        assertEquals(new Location(world, 10.5, 64, -3.5, 0, 90), admin.getLocation());

        run(command, "north");
        assertEquals(-180f, admin.getLocation().getYaw());
        run(command, "south");
        assertEquals(0f, admin.getLocation().getYaw());
        run(command, "east");
        assertEquals(-90f, admin.getLocation().getYaw());
        run(command, "west");
        assertEquals(90f, admin.getLocation().getYaw());
        run(command, "up");
        assertEquals(90f, admin.getLocation().getPitch());

        assertEquals(List.of("EAST"), command.processTabComplete(admin, new String[]{"e"}).stream()
                .filter(s -> s.equals("EAST")).toList());
        assertEquals("NONE", command.getArgumentType(2));
    }

    @Test
    @DisplayName("View distance must be a number from 3 to 32")
    void viewDistance() {
        // Setting a valid distance needs world view distances, which MockBukkit doesn't implement
        final SetViewDistanceCommand command = new SetViewDistanceCommand();

        run(command);
        run(command, "two");
        run(command, "40");
        run(command, "2");

        assertEquals(List.of("core.command.setviewdistance.usage", "core.command.setviewdistance.invalid_number",
                "core.command.setviewdistance.out_of_range", "core.command.setviewdistance.out_of_range"), keys(admin));
    }

    private void run(ICommand command, String... args) {
        final String id = admin.getUniqueId().toString();
        command.execute(admin, new Client(1, new Gamer(1, id), id, "Admin", Rank.ADMIN), args);
    }

    private static ICommand sub(GamemodeCommand command, String name) {
        return command.getSubCommand(name).orElseThrow();
    }

    private static List<String> keys(PlayerMock player) {
        final List<String> keys = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            final String key = key(message);
            if (key != null) {
                keys.add(key);
            }
        }
        return keys;
    }

    private static String key(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = key(child);
            if (key != null) {
                return key;
            }
        }
        return null;
    }
}
