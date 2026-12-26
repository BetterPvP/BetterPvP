package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.BuildPicture;
import me.mykindos.betterpvp.buildmod.protocol.FindPicture;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/** The pictures of builds that the server sent, until the player leaves it. */
final class BuildAlbum {

    private final Map<String, Identifier> pictures = new HashMap<>();
    /** When the picture of each build was taken that was asked for last. */
    private final Map<String, Long> asked = new HashMap<>();
    private int added;

    /** Asks for the picture when there is a newer one. Null while there is none. */
    @Nullable Identifier find(BuildPage.Build build) {
        if (build.getPictured() != 0 && !Long.valueOf(build.getPictured()).equals(asked.put(build.getName(), build.getPictured()))) {
            ClientPlayNetworking.send(BuildPayload.of(new FindPicture(build.getName())));
        }
        return pictures.get(build.getName());
    }

    void show(BuildPicture picture) {
        // Only what was asked for, since any server can send one
        if (picture.getBuild() == null || !asked.containsKey(picture.getBuild())) {
            return;
        }
        final NativeImage image = picture.bytes().map(BuildAlbum::read).orElse(null);
        if (image != null) {
            final Identifier place = Identifier.fromNamespaceAndPath("betterpvp-build", "picture/" + added++);
            Minecraft.getInstance().getTextureManager().register(place, new DynamicTexture(place::toString, image));
            final Identifier before = pictures.put(picture.getBuild(), place);
            if (before != null) {
                Minecraft.getInstance().getTextureManager().release(before);
            }
        }
    }

    /** Null when it is broken or of another size. */
    private static @Nullable NativeImage read(byte[] jpeg) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(jpeg))) {
            final ImageReader reader = ImageIO.getImageReadersByFormatName("jpeg").next();
            try {
                reader.setInput(in);
                if (reader.getWidth(0) != BuildPicture.WIDTH || reader.getHeight(0) != BuildPicture.HEIGHT) {
                    return null;
                }
                final BufferedImage picture = reader.read(0);
                final NativeImage image = new NativeImage(BuildPicture.WIDTH, BuildPicture.HEIGHT, false);
                for (int y = 0; y < BuildPicture.HEIGHT; y++) {
                    for (int x = 0; x < BuildPicture.WIDTH; x++) {
                        image.setPixel(x, y, picture.getRGB(x, y));
                    }
                }
                return image;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException broken) {
            // The reader has both for a file that makes no sense
            return null;
        }
    }

    void clear() {
        pictures.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        pictures.clear();
        asked.clear();
    }
}
