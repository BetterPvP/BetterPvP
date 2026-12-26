package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import me.mykindos.betterpvp.buildmod.protocol.BuildPicture;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

/**
 * Takes the picture of a build when the escape menu or the chat opens, since every way out goes through one of them and
 * afterwards it is too late. The menus aren't in it, and neither are our boxes and names.
 */
final class BuildCamera {

    /** Reading a picture back takes the game a moment. */
    private static final long LEAST_MILLIS = 5000;
    /** What the world needs to arrive. The earlier picture is better than half of one. */
    private static final int LEAST_TICKS = 200;

    private long last;
    private @Nullable ClientLevel level;
    private int ticksIn;
    private boolean aimed;
    /** Whether a tick went by without our boxes, which stay until the next one. */
    private boolean ready;

    void aim() {
        if (Util.getMillis() - last >= LEAST_MILLIS && ticksIn >= LEAST_TICKS) {
            aimed = true;
            WorldMarks.hidden = true;
        }
    }

    /** Call this after the boxes of a tick are drawn. */
    void tick(Minecraft client) {
        ticksIn = client.level == level ? ticksIn + 1 : 0;
        level = client.level;
        ready = aimed;
    }

    void cancel() {
        aimed = false;
        ready = false;
        WorldMarks.hidden = false;
    }

    /** Call this when the world is drawn, and nothing over it yet. */
    void shoot(Minecraft client) {
        if (!ready) {
            return;
        }
        cancel();
        last = Util.getMillis();
        final ClientLevel shown = client.level;
        Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> Util.backgroundExecutor().execute(() -> {
            final byte[] jpeg = toJpeg(image);
            client.execute(() -> {
                if (client.level == shown && client.player != null) {
                    ClientPlayNetworking.send(BuildPayload.of(BuildPicture.of(shown.dimension().identifier().toString(), 0, jpeg)));
                }
            });
        }));
    }

    /** Cuts off what doesn't fit the shape of a picture. */
    private static byte[] toJpeg(NativeImage image) {
        try (image; NativeImage small = new NativeImage(BuildPicture.WIDTH, BuildPicture.HEIGHT, false)) {
            final int width = Math.min(image.getWidth(), image.getHeight() * BuildPicture.WIDTH / BuildPicture.HEIGHT);
            final int height = Math.min(image.getHeight(), image.getWidth() * BuildPicture.HEIGHT / BuildPicture.WIDTH);
            image.resizeSubRectTo((image.getWidth() - width) / 2, (image.getHeight() - height) / 2, width, height, small);
            final BufferedImage picture = new BufferedImage(BuildPicture.WIDTH, BuildPicture.HEIGHT, BufferedImage.TYPE_INT_RGB);
            picture.setRGB(0, 0, BuildPicture.WIDTH, BuildPicture.HEIGHT, small.getPixels(), 0, BuildPicture.WIDTH);
            float quality = 0.85F;
            byte[] jpeg = write(picture, quality);
            while (jpeg.length > BuildPicture.MOST_BYTES) {
                quality *= 0.8F;
                jpeg = write(picture, quality);
            }
            return jpeg;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static byte[] write(BufferedImage picture, float quality) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            final ImageWriteParam how = writer.getDefaultWriteParam();
            how.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            how.setCompressionQuality(quality);
            writer.write(null, new IIOImage(picture, null, null), how);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
