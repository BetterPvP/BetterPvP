package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.HeldItemPart;
import dev.brauw.golem.api.Play;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.format.Animation;
import io.papermc.paper.datacomponent.DataComponentTypes;
import lombok.AccessLevel;
import lombok.CustomLog;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.core.world.settler.SettlerTool;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The right hand of a settler that has tools. A tool grows out of the pocket when it is pulled out and shrinks back into
 * it when it is put away. The bone for it and all of its clips come from one model without cubes, which Core brings along.
 */
@CustomLog
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
final class ToolHand {

    static final String MODEL = "constructor_tools";
    static final String FILE = "models/" + MODEL + ".bbmodel";
    static final String POCKET = "pocket";
    static final String PULL_OUT = "pull_out";
    static final String PUT_AWAY = "put_away";

    /** Any layer is above the clips that a settler stands, walks and works with. */
    private static final int LAYER = 0;
    private static final float BLEND = 0.15f;

    private final ShownModel model;
    private final HeldItemPart hand;
    private final List<SettlerTool> tools;
    /** The one that is out, or was last. */
    @Nullable private SettlerTool tool;
    private boolean out;

    /** Gives Golem the model. It reads its models once all plugins are enabled, so this has to come before that. */
    static void install(@NotNull Path golem) {
        final Path file = golem.resolve(FILE);
        try (InputStream shipped = Objects.requireNonNull(ToolHand.class.getResourceAsStream("/" + FILE))) {
            Files.createDirectories(file.getParent());
            Files.copy(shipped, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            log.error("Could not give Golem the model {}, so settlers work without tools", MODEL, exception).submit();
        }
    }

    /** Nothing when the model has no right arm, or Golem doesn't have the tools' own. */
    static @NotNull Optional<ToolHand> on(@NotNull ShownModel model, @NotNull List<SettlerTool> tools) {
        final Optional<HeldItemPart> hand = model.getBone("right_arm")
                .flatMap(arm -> arm.add(MODEL, "tool_arm"))
                .flatMap(added -> model.getBone("tool"))
                .flatMap(bone -> bone.getPart(HeldItemPart.class));
        hand.ifPresent(part -> model.getAnimations()
                .play(Play.builder().model(MODEL).animation(POCKET).loop(Animation.Loop.LOOP).build()));
        return hand.map(part -> new ToolHand(model, part, tools));
    }

    boolean hasSeveral() {
        return tools.size() > 1;
    }

    /** Takes out a tool other than the last one, if it has any. */
    @NotNull SettlerTool pullOut() {
        final List<SettlerTool> others = hasSeveral() ? tools.stream().filter(other -> other != tool).toList() : tools;
        tool = others.get(ThreadLocalRandom.current().nextInt(others.size()));
        out = true;

        final ItemStack item = ItemStack.of(Material.PAPER);
        item.setData(DataComponentTypes.ITEM_MODEL, tool.getItem());
        hand.setItem(item);
        play(PULL_OUT);
        return tool;
    }

    void putAway() {
        if (out) {
            out = false;
            play(PUT_AWAY);
        }
    }

    private void play(String clip) {
        model.getAnimations().play(Play.builder().model(MODEL).animation(clip).layer(LAYER)
                .blendIn(BLEND).blendOut(BLEND).force(true).build());
    }
}
