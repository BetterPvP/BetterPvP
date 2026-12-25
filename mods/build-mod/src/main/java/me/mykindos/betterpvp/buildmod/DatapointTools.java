package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.DatapointAnswer;
import me.mykindos.betterpvp.buildmod.protocol.FindChoices;
import me.mykindos.betterpvp.buildmod.protocol.PutDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.RemoveDatapoint;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientHotbarScrollEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Places and changes datapoints. While it is on, its bar shows instead of the hotbar and gets the keys and clicks of the
 * hotbar. The game never hears of those, so the inventory stays as it is.
 */
@RequiredArgsConstructor
final class DatapointTools {

    private static final double REACH = 96;
    private static final int MOST_RECENT = 8;

    @Getter
    private final DatapointView view;
    private final KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("betterpvp-build", "datapoints"));
    private final KeyMapping swap = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.betterpvp-build.bar", InputConstants.KEY_B, category));
    private final KeyMapping finish = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.betterpvp-build.finish", InputConstants.KEY_RETURN, category));
    /** The types that were placed last, the newest first. */
    @Getter
    private final List<DatapointType> recent = new ArrayList<>();
    private boolean on;
    @Getter
    private Shape shape = Shape.POINT;
    /** The spots clicked so far, for a shape that takes more than one. */
    private final List<Vec3> drawn = new ArrayList<>();
    /** The datapoint that gets another place. */
    private @Nullable DatapointDraft moving;
    private int request;
    /** What the last request was sent from. */
    private @Nullable DatapointScreen saving;
    private @Nullable FindChoices asked;
    private @Nullable Choices choices;

    void register() {
        // Before the game looks at the keys
        ClientTickEvents.START_CLIENT_TICK.register(this::readKeys);
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            if (isOn(client) && clicks > 0) {
                click(client);
            }
            return isOn(client);
        });
        ClientHotbarScrollEvents.ALLOW.register((inventory, from, to, horizontal, vertical) -> {
            if (!isOn(Minecraft.getInstance())) {
                return true;
            }
            final double amount = vertical == 0 ? -horizontal : vertical;
            choose(Math.floorMod(shape.ordinal() - (int) Math.signum(amount), Shape.values().length));
            return false;
        });
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, hotbar -> (graphics, delta) -> {
            if (isOn(Minecraft.getInstance())) {
                DatapointBar.extract(graphics, shape, label());
            } else {
                hotbar.extractRenderState(graphics, delta);
            }
        });
    }

    private boolean isOn(Minecraft client) {
        return on && view.isShown(client);
    }

    private Component label() {
        if (moving != null) {
            return Component.translatable("betterpvp-build.bar.move", view.nameOf(moving.toMessage()));
        }
        final Component name = Component.translatable("betterpvp-build.shape." + shape.name().toLowerCase(Locale.ROOT));
        return canFinish() ? Component.translatable("betterpvp-build.bar.finish", name, finish.getTranslatedKeyMessage()) : name;
    }

    private void readKeys(Minecraft client) {
        while (swap.consumeClick()) {
            on = !on && view.isShown(client);
            reset();
        }
        if (!isOn(client)) {
            reset();
            return;
        }
        for (int slot = 0; slot < client.options.keyHotbarSlots.length; slot++) {
            while (client.options.keyHotbarSlots[slot].consumeClick()) {
                if (slot < Shape.values().length) {
                    choose(slot);
                }
            }
        }
        while (finish.consumeClick()) {
            if (canFinish()) {
                place(client);
            }
        }
        while (client.options.keyUse.consumeClick()) {
            useAt(client);
        }
        client.options.keyUse.setDown(false);
        // These would change the inventory behind the bar
        while (client.options.keyPickItem.consumeClick() || client.options.keyDrop.consumeClick() || client.options.keySwapOffhand.consumeClick()) {
            // Taking the click is all
        }
    }

    void clear() {
        on = false;
        saving = null;
        reset();
        forgetChoices();
    }

    /** The server can know more by the time that a list opens again. */
    void forgetChoices() {
        asked = null;
        choices = null;
    }

    private void reset() {
        drawn.clear();
        moving = null;
    }

    private void choose(int index) {
        reset();
        shape = Shape.values()[index];
    }

    private boolean canFinish() {
        return shape == Shape.PATH && drawn.size() >= 2 || shape == Shape.POLYGON && !drawn.isEmpty() && drawn.size() % 2 == 0;
    }

    /** What is aimed at, or where the player is when that is nothing. A box is made of blocks. */
    private Vec3 spot(Minecraft client) {
        if (shape == Shape.PERSPECTIVE) {
            return client.player.position();
        }
        final HitResult hit = client.player.pick(REACH, 1, false);
        final boolean blocks = shape == Shape.BOX || shape == Shape.POLYGON;
        if (hit instanceof BlockHitResult block && hit.getType() != HitResult.Type.MISS) {
            return blocks ? Vec3.atLowerCornerOf(block.getBlockPos()) : hit.getLocation();
        }
        return blocks ? Vec3.atLowerCornerOf(client.player.blockPosition()) : client.player.position();
    }

    private void click(Minecraft client) {
        drawn.add(spot(client));
        if (shape == Shape.POINT || shape == Shape.PERSPECTIVE || shape == Shape.BOX && drawn.size() == 2) {
            place(client);
        }
    }

    /** Opens the properties of a new datapoint. One that moves keeps what it has. */
    private void place(Minecraft client) {
        final DatapointDraft draft = moving == null ? new DatapointDraft(shape) : moving;
        final boolean faces = shape == Shape.PERSPECTIVE;
        draft.place(drawn.stream().map(at -> new Datapoint.Position(round(at.x), round(at.y), round(at.z))).toList(),
                faces ? client.player.getYRot() % 360 : 0, faces ? client.player.getXRot() : 0);
        final DatapointScreen screen = new DatapointScreen(this, draft);
        final boolean isNew = moving == null;
        reset();
        if (isNew) {
            client.gui.setScreen(screen);
            screen.pickType();
        } else {
            screen.save();
        }
    }

    private static double round(double coordinate) {
        return Math.round(coordinate * 1000) / 1000.0;
    }

    /** Takes back a click, or opens the datapoint that is aimed at. */
    private void useAt(Minecraft client) {
        if (!drawn.isEmpty()) {
            drawn.removeLast();
        } else if (moving != null) {
            moving = null;
        } else {
            view.aimedAt(client).ifPresent(datapoint -> client.gui.setScreen(new DatapointScreen(this, new DatapointDraft(datapoint, view.typeOf(datapoint)))));
        }
    }

    /** Shows what a click would do. */
    void tick(Minecraft client) {
        if (!isOn(client) || client.gui.screen() != null) {
            view.marked = null;
            return;
        }
        view.marked = drawn.isEmpty() && moving == null ? view.aimedAt(client).map(Datapoint::getId).orElse(null) : null;
        final List<Vec3> positions = Stream.concat(drawn.stream(), Stream.of(spot(client))).toList();
        if (shape != Shape.PERSPECTIVE) {
            view.preview(shape, positions);
        }
    }

    void move(DatapointDraft draft) {
        choose(draft.getShape().ordinal());
        moving = draft;
        Minecraft.getInstance().gui.setScreen(null);
    }

    void save(DatapointScreen screen, DatapointDraft draft) {
        saving = screen;
        if (draft.getType() != null) {
            recent.remove(draft.getType());
            recent.addFirst(draft.getType());
            if (recent.size() > MOST_RECENT) {
                recent.removeLast();
            }
        }
        final BuildPayload message = BuildPayload.of(new PutDatapoint(++request, draft.toMessage()));
        if (message.fits()) {
            ClientPlayNetworking.send(message);
        } else {
            answer(new DatapointAnswer(request, Component.translatable("betterpvp-build.datapoint.too-long").getString(), null));
        }
    }

    void delete(DatapointDraft draft) {
        Minecraft.getInstance().gui.setScreen(null);
        ClientPlayNetworking.send(BuildPayload.of(new RemoveDatapoint(draft.getId())));
    }

    void answer(DatapointAnswer answer) {
        if (saving == null || answer.getRequest() != request) {
            return;
        }
        final Minecraft client = Minecraft.getInstance();
        final DatapointScreen screen = saving;
        saving = null;
        if (answer.getProblem() != null) {
            screen.refuse(answer.getProblem(), answer.getProperty());
            // It can have been saved without a screen, after a move
            if (client.gui.screen() == null) {
                client.gui.setScreen(screen);
            } else if (client.gui.screen() != screen) {
                client.player.sendSystemMessage(Component.literal(answer.getProblem()).withColor(PanelScreen.ORANGE));
            }
        } else if (client.gui.screen() == screen || client.gui.screen() instanceof PickScreen) {
            client.gui.setScreen(null);
        }
    }

    /** What a property can be. Empty until the server has answered, and then the list shows again. */
    Choices choices(DatapointType type, DatapointProperty property, String search) {
        final FindChoices wanted = new FindChoices(type.getId(), property.getKey(), search);
        if (choices != null && new FindChoices(choices.getDatapointType(), choices.getProperty(), choices.getSearch()).equals(wanted)) {
            return choices;
        }
        if (!wanted.equals(asked)) {
            asked = wanted;
            ClientPlayNetworking.send(BuildPayload.of(wanted));
        }
        return new Choices(type.getId(), property.getKey(), search, 0, List.of());
    }

    void show(Choices sent) {
        if (sent.getValues() == null || sent.getValues().stream().anyMatch(Objects::isNull)) {
            return;
        }
        choices = sent;
        asked = null;
        if (Minecraft.getInstance().gui.screen() instanceof PickScreen screen) {
            screen.foot = sent.getFound() <= sent.getValues().size() ? null : Component.translatable("betterpvp-build.pick.first", sent.getValues().size(), sent.getFound());
            screen.show();
        }
    }
}
