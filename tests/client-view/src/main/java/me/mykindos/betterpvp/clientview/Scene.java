package me.mykindos.betterpvp.clientview;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.joml.Vector2d;

import java.nio.file.Path;

/** The steps a scene file can use, one per line. README.md lists them. */
final class Scene {

    private final ClientGameTestContext context;
    private final TestInput input;
    private final Path screenshots;

    Scene(ClientGameTestContext context, Path screenshots) {
        this.context = context;
        this.input = context.getInput();
        this.screenshots = screenshots;
    }

    /** Reads a step without playing it, so a mistake in a scene shows before the client joins. */
    Runnable read(String line) {
        final String[] words = line.split("\\s+");
        final String rest = line.substring(words[0].length()).trim();
        final Runnable step = switch (words[0]) {
            case "wait" -> {
                final double seconds = Double.parseDouble(rest);
                yield () -> waitSeconds(seconds);
            }
            case "command" -> () -> context.runOnClient(client -> client.player.connection.sendCommand(rest));
            case "look" -> {
                final float yaw = Float.parseFloat(words[1]);
                final float pitch = Float.parseFloat(words[2]);
                yield () -> input.lookAt(yaw, pitch);
            }
            case "key" -> {
                final InputConstants.Key key = InputConstants.getKey("key.keyboard." + rest);
                yield () -> input.pressKey(key);
            }
            case "hold" -> {
                final InputConstants.Key key = InputConstants.getKey("key.keyboard." + words[1]);
                final double seconds = Double.parseDouble(words[2]);
                yield () -> hold(key, seconds);
            }
            case "click", "rightclick", "hover" -> {
                final int slot = Integer.parseInt(rest);
                yield switch (words[0]) {
                    case "click" -> () -> clickAt(slot(slot), InputConstants.MOUSE_BUTTON_LEFT);
                    case "rightclick" -> () -> clickAt(slot(slot), InputConstants.MOUSE_BUTTON_RIGHT);
                    default -> () -> moveTo(slot(slot));
                };
            }
            case "press" -> () -> clickAt(button(rest), InputConstants.MOUSE_BUTTON_LEFT);
            case "shot" -> () -> shot(rest);
            default -> throw new IllegalArgumentException("Unknown step");
        };
        return () -> {
            System.out.println("[client-view] " + line);
            step.run();
            if (context.computeOnClient(client -> client.level == null)) {
                throw new IllegalStateException("The client is no longer on the server after: " + line);
            }
        };
    }

    void shot(String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(screenshots));
    }

    // By the clock, since a slow renderer ticks slower than the server
    private void waitSeconds(double seconds) {
        final long deadline = System.nanoTime() + (long) (seconds * 1_000_000_000L);
        while (System.nanoTime() < deadline) {
            context.waitTick();
        }
    }

    private void hold(InputConstants.Key key, double seconds) {
        input.holdKey(key);
        waitSeconds(seconds);
        input.releaseKey(key);
    }

    private void moveTo(Vector2d position) {
        input.setCursorPos(position.x, position.y);
        context.waitTicks(2);
    }

    private void clickAt(Vector2d position, int mouseButton) {
        moveTo(position);
        input.pressMouse(mouseButton);
        context.waitTick();
    }

    private Vector2d slot(int index) {
        return context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof AbstractContainerScreen<?> menu)) {
                throw new IllegalStateException("No menu is open to use slot " + index + " of");
            }
            final Slot slot = menu.getMenu().getSlot(index);
            return onWindow(client, corner(menu, "leftPos") + slot.x + 8, corner(menu, "topPos") + slot.y + 8);
        });
    }

    private Vector2d button(String label) {
        return context.computeOnClient(client -> {
            final Screen screen = client.gui.screen();
            final AbstractWidget found = screen == null ? null : find(screen, label);
            if (found == null) {
                throw new IllegalStateException("No button on screen says " + label);
            }
            return onWindow(client, found.getX() + found.getWidth() / 2.0, found.getY() + found.getHeight() / 2.0);
        });
    }

    private static AbstractWidget find(ContainerEventHandler parent, String label) {
        for (GuiEventListener child : parent.children()) {
            if (child instanceof AbstractWidget widget && widget.getMessage().getString().equals(label)) {
                return widget;
            }
            if (child instanceof ContainerEventHandler nested) {
                final AbstractWidget found = find(nested, label);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static Vector2d onWindow(Minecraft client, double x, double y) {
        final double scale = client.getWindow().getGuiScale();
        return new Vector2d(x * scale, y * scale);
    }

    // The menu's corner is protected, and nothing public gives it
    private static int corner(AbstractContainerScreen<?> menu, String field) {
        try {
            final var corner = AbstractContainerScreen.class.getDeclaredField(field);
            corner.setAccessible(true);
            return corner.getInt(menu);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
