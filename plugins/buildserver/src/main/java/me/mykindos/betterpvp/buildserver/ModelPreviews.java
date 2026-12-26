package me.mykindos.betterpvp.buildserver;

import dev.brauw.golem.api.Forma;
import dev.brauw.golem.format.Bone;
import dev.brauw.golem.format.BoneName;
import dev.brauw.golem.format.BonePlace;
import dev.brauw.golem.format.Face;
import dev.brauw.golem.format.Frames;
import dev.brauw.golem.format.Model;
import dev.brauw.golem.format.Texture;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.Effects;
import me.mykindos.betterpvp.buildmod.protocol.ModelMotion;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.Messenger;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3fc;

/** Tells the mod how models move, so that its menus can draw many of them at once. Golem works out the movement. */
@Singleton
class ModelPreviews {

    /** What a model does when it isn't told to do anything else. */
    private static final String IDLE = "idle";
    /** The mod fills in what is between two moments. */
    private static final double MOMENTS_A_SECOND = 10;
    private static final int MOST_MOMENTS = 200;
    /** The most opaque that a pixel is, out of 255, when nobody sees it. */
    private static final int CLEAR = 25;

    private final BuildServerPlugin plugin;
    private final Forma forma;
    private final Executor main;
    /** The models that the effects were last found in. */
    private List<Model> searched = List.of();
    private CompletableFuture<Effects> effects = CompletableFuture.completedFuture(new Effects(List.of()));

    @Inject
    ModelPreviews(BuildServerPlugin plugin, Forma forma) {
        this.plugin = plugin;
        this.forma = forma;
        this.main = plugin.getServer().getScheduler().getMainThreadExecutor(plugin);
    }

    /** Sends one without bones for a model that this server doesn't have or can't show. The mod waits for an answer to each. */
    void send(Player player, String name, @Nullable String animation) {
        final ModelMotion none = new ModelMotion(name, animation, 0, 1, List.of(), ModelMotion.pack(new float[0]));
        final Model model = forma.model(name).orElse(null);
        CompletableFuture.supplyAsync(() -> model == null ? none : tryMotionOf(model, animation).orElse(none))
                .thenAcceptAsync(motion -> ModMessages.send(plugin, player, motion), main);
    }

    private Optional<ModelMotion> tryMotionOf(Model model, @Nullable String animation) {
        try {
            final ModelMotion motion = motionOf(model, animation);
            if (BuildModCodec.encode(motion).length <= Messenger.MAX_MESSAGE_SIZE) {
                return Optional.of(motion);
            }
            plugin.getSLF4JLogger().warn("{} moves too much to show in the build mod's menus", model.getName());
        } catch (RuntimeException e) {
            plugin.getSLF4JLogger().error("Could not work out how {} moves", model.getName(), e);
        }
        return Optional.empty();
    }

    void sendEffects(Player player) {
        final List<Model> models = List.copyOf(forma.models());
        if (!models.equals(searched)) {
            searched = models;
            effects = CompletableFuture.supplyAsync(() -> new Effects(models.parallelStream().filter(this::looksLikeEffect).map(Model::getName).sorted().toList()));
        }
        effects.thenAcceptAsync(found -> ModMessages.send(plugin, player, found), main);
    }

    /** One broken model doesn't hide the others. */
    private boolean looksLikeEffect(Model model) {
        try {
            return isEffect(model);
        } catch (RuntimeException e) {
            plugin.getSLF4JLogger().error("Could not look at {}", model.getName(), e);
            return false;
        }
    }

    private ModelMotion motionOf(Model model, @Nullable String wanted) {
        final Set<String> known = model.getAnimations().keySet();
        final String animation = Stream.of(Objects.requireNonNullElse(wanted, IDLE), IDLE).filter(known::contains).findFirst()
                // An effect shows what it is by any of them
                .orElseGet(() -> isEffect(model) ? known.stream().findFirst().orElse(null) : null);
        final double seconds = animation == null ? 0 : model.getAnimations().get(animation).getLength();
        final int moments = Math.clamp(Math.round(seconds * MOMENTS_A_SECOND), 1, MOST_MOMENTS);
        final List<Map<String, BonePlace>> places = IntStream.range(0, moments).mapToObj(moment -> placesOf(model, animation, seconds * moment / moments)).toList();
        final List<Bone> bones = drawn(model);
        final float[] numbers = new float[bones.size() * ModelMotion.NUMBERS * moments];
        for (int bone = 0; bone < bones.size(); bone++) {
            for (int moment = 0; moment < moments; moment++) {
                final float[] place = numbersOf(places.get(moment).get(bones.get(bone).getId()));
                for (int number = 0; number < place.length; number++) {
                    numbers[(bone * ModelMotion.NUMBERS + number) * moments + moment] = place[number];
                }
            }
        }
        return new ModelMotion(model.getName(), wanted, (float) seconds, moments, bones.stream().map(Bone::getName).toList(), ModelMotion.pack(numbers));
    }

    private Map<String, BonePlace> placesOf(Model model, @Nullable String animation, double seconds) {
        return forma.places(model, animation, seconds, true).stream().collect(Collectors.toMap(BonePlace::getBone, Function.identity(), (first, second) -> first));
    }

    private static float[] numbersOf(BonePlace place) {
        final Vector3fc at = place.getPosition();
        // The other half of all quaternions mean the same turns
        final Quaternionf turn = new Quaternionf(place.getTurn());
        if (turn.w < 0) {
            turn.set(-turn.x, -turn.y, -turn.z, -turn.w);
        }
        final Vector3fc size = place.getSize();
        return new float[]{at.x(), at.y(), at.z(), turn.x, turn.y, turn.z, turn.w, size.x(), size.y(), size.z()};
    }

    private static List<Bone> drawn(Model model) {
        return model.allBones().filter(bone -> !bone.getCubes().isEmpty() && bone.getTags().stream().noneMatch(tag -> BoneName.UNSEEN.contains(tag.getName()))).toList();
    }

    /** Whether every part of its textures that shows at first is see-through. */
    private boolean isEffect(Model model) {
        final Map<String, BonePlace> places = placesOf(model, model.getAnimations().containsKey(IDLE) ? IDLE : null, 0);
        final Map<Texture, BufferedImage> images = new IdentityHashMap<>();
        return drawn(model).stream().filter(bone -> places.get(bone.getId()).getSize().length() > 0).flatMap(bone -> bone.getCubes().stream())
                .flatMap(cube -> cube.getFaces().values().stream()).noneMatch(face -> isVisible(face, images.computeIfAbsent(face.getTexture(), ModelPreviews::read)));
    }

    private static BufferedImage read(Texture texture) {
        try {
            return ImageIO.read(new ByteArrayInputStream(texture.getPng()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean isVisible(Face face, BufferedImage image) {
        final Frames frames = face.getTexture().getFrames();
        final int width = frames == null ? image.getWidth() : frames.getWidth();
        final int height = frames == null ? image.getHeight() : frames.getHeight();
        final int top = frames == null ? 0 : frames.getOrder().getFirst().getIndex() * height;
        final int[] across = pixels(face.getLeft(), face.getRight(), width);
        final int[] down = pixels(face.getTop(), face.getBottom(), height);
        return IntStream.range(down[0], down[1]).anyMatch(y -> IntStream.range(across[0], across[1]).anyMatch(x -> image.getRGB(x, top + y) >>> 24 > CLEAR));
    }

    /** The pixels between two places on a texture, which run backwards on a flipped face. */
    private static int[] pixels(float from, float to, int size) {
        final int first = Math.round(Math.min(from, to) * size);
        return new int[]{Math.clamp(first, 0, size), Math.clamp(Math.max(first + 1, Math.round(Math.max(from, to) * size)), 0, size)};
    }
}
