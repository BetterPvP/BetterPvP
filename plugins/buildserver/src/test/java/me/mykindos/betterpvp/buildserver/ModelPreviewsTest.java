package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.brauw.golem.api.Forma;
import dev.brauw.golem.format.Animation;
import dev.brauw.golem.format.Bone;
import dev.brauw.golem.format.BonePlace;
import dev.brauw.golem.format.BoneTag;
import dev.brauw.golem.format.Cube;
import dev.brauw.golem.format.Face;
import dev.brauw.golem.format.Model;
import dev.brauw.golem.format.Side;
import dev.brauw.golem.format.Texture;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.Effects;
import me.mykindos.betterpvp.buildmod.protocol.ModelMotion;
import org.bukkit.plugin.Plugin;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.LoggerFactory;

@DisplayName("How models move, for the mod's menus")
class ModelPreviewsTest {

    private final Forma forma = mock(Forma.class);
    private final List<Object> sent = new ArrayList<>();
    private ServerMock server;
    private ModelPreviews previews;
    private PlayerMock mira;

    @BeforeEach
    void boot() {
        server = MockBukkit.mock();
        final BuildServerPlugin plugin = mock(BuildServerPlugin.class);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getSLF4JLogger()).thenReturn(LoggerFactory.getLogger("test"));
        when(plugin.isEnabled()).thenReturn(true);
        previews = new ModelPreviews(plugin, forma);
        mira = new PlayerMock(server, "Mira") {
            @Override
            public void sendPluginMessage(Plugin source, String channel, byte[] message) {
                sent.add(BuildModCodec.decode(message).orElseThrow());
            }
        };
        server.addPlayer(mira);
        // One block to the side for every second
        when(forma.places(any(), any(), anyDouble(), eq(true))).thenAnswer(call -> call.<Model>getArgument(0).allBones()
                .map(bone -> new BonePlace(bone.getId(), new Vector3f((float) call.<Double>getArgument(2).doubleValue(), call.getArgument(1) == null ? 0 : 1, 0),
                        new Quaternionf(0, 0, 0, -1), new Vector3f(1))).toList());
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    private static Model model(String name, int alpha, Map<String, Float> animations, Bone... bones) {
        final Map<String, Animation> read = animations.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> new Animation(entry.getKey(), Animation.Loop.LOOP, false, entry.getValue(), Map.of(), List.of())));
        return new Model(name, bones.length == 0 ? List.of(bone("post", alpha)) : List.of(bones), List.of(), read, null, 0);
    }

    private static Bone bone(String name, int alpha, BoneTag... tags) {
        final BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                // The right half is on no face
                image.setRGB(x, y, x < 8 ? alpha << 24 : 0xFFFFFFFF);
            }
        }
        final ByteArrayOutputStream png = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", png);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        final Face face = new Face(new Texture("wood", png.toByteArray(), 16, 16, false, null), 0.5F, 0, 0, 1, 0);
        final Vector3f zero = new Vector3f();
        return new Bone(name, name, List.of(tags), zero, zero, List.of(new Cube(zero, new Vector3f(16), 0, zero, zero, 0, true, Map.of(Side.NORTH, face))), false, List.of());
    }

    private ModelMotion ask(Model model, String animation) {
        when(forma.model(model.getName())).thenReturn(Optional.of(model));
        previews.send(mira, model.getName(), animation);
        return (ModelMotion) answer();
    }

    /** What arrives once the work beside the main thread is done. */
    private Object answer() {
        final long end = System.nanoTime() + 10_000_000_000L;
        while (sent.isEmpty() && System.nanoTime() < end) {
            server.getScheduler().performOneTick();
            Thread.onSpinWait();
        }
        return sent.removeFirst();
    }

    @Test
    @DisplayName("hold where every bone is, ten times a second")
    void moves() {
        final ModelMotion motion = ask(model("lamp", 255, Map.of("idle", 0.3F, "swing", 0.5F)), "swing");
        assertEquals(List.of("lamp", "swing", 0.5F, 5, List.of("post")), List.of(motion.getModel(), motion.getAnimation(), motion.getSeconds(), motion.getMoments(), motion.getBones()));
        final float[] numbers = motion.unpack().orElseThrow();
        assertArrayEquals(new float[]{0, 0.1F, 0.2F, 0.3F, 0.4F}, Arrays.copyOf(numbers, 5), 0.001F);
        // The same turn, with its last number above zero
        assertArrayEquals(new float[]{1, 1, 1, 1, 1}, Arrays.copyOfRange(numbers, 6 * 5, 7 * 5));
    }

    @Test
    @DisplayName("are of the idle animation, or stand still without one")
    void idles() {
        final ModelMotion idle = ask(model("lamp", 255, Map.of("idle", 0.3F, "swing", 0.5F)), null);
        assertEquals(3, idle.getMoments());
        assertNull(idle.getAnimation());
        assertEquals(3, ask(model("lamp", 255, Map.of("idle", 0.3F)), "gone").getMoments());

        final ModelMotion still = ask(model("bench", 255, Map.of("swing", 0.5F)), null);
        assertEquals(1, still.getMoments());
        assertEquals(0, still.getSeconds());
        assertEquals(0, still.unpack().orElseThrow()[1]);
    }

    @Test
    @DisplayName("stay small for a long animation, and leave out what Golem never shows")
    void limits() {
        final Bone hidden = bone("hitbox", 255, new BoneTag("ob", Map.of()));
        final ModelMotion motion = ask(model("lamp", 255, Map.of("idle", 3600F), bone("post", 255), hidden), null);
        assertEquals(200, motion.getMoments());
        assertEquals(List.of("post"), motion.getBones());
    }

    @Test
    @DisplayName("have no bones for a model that isn't there")
    void unknown() {
        when(forma.model("gone")).thenReturn(Optional.empty());
        previews.send(mira, "gone", null);
        assertEquals(List.of(), ((ModelMotion) answer()).getBones());
    }

    @Test
    @DisplayName("of a broken model have no bones, and don't hide which others are effects")
    void broken() {
        final Model broken = model("broken", 255, Map.of("idle", 1F));
        when(forma.places(eq(broken), any(), anyDouble(), eq(true))).thenReturn(List.of());
        assertEquals(List.of(), ask(broken, null).getBones());

        when(forma.models()).thenAnswer(call -> List.of(broken, model("smoke", 10, Map.of("puff", 1F))));
        previews.sendEffects(mira);
        assertEquals(new Effects(List.of("smoke")), answer());
    }

    @Test
    @DisplayName("tell which models are effects, by what can be seen of them")
    void effects() {
        final Model lamp = model("lamp", 255, Map.of("idle", 1F));
        final Model smoke = model("smoke", 10, Map.of("puff", 1F));
        when(forma.models()).thenAnswer(call -> List.of(smoke, lamp));
        previews.sendEffects(mira);
        assertEquals(new Effects(List.of("smoke")), answer());
        assertEquals(10, ask(smoke, null).getMoments());

        when(forma.models()).thenAnswer(call -> List.of(lamp));
        previews.sendEffects(mira);
        assertEquals(new Effects(List.of()), answer());
    }
}
