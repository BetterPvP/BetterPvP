package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.Center;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.DatapointAnswer;
import me.mykindos.betterpvp.buildmod.protocol.FindAnimations;
import me.mykindos.betterpvp.buildmod.protocol.FindChoices;
import me.mykindos.betterpvp.buildmod.protocol.GoTo;
import me.mykindos.betterpvp.buildmod.protocol.ModelAnimations;
import me.mykindos.betterpvp.buildmod.protocol.Noclip;
import me.mykindos.betterpvp.buildmod.protocol.PutDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.RemoveDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.TurnIntoModels;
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
    private final KeyMapping swap = key("bar", InputConstants.KEY_B);
    private final KeyMapping noclip = key("noclip", InputConstants.KEY_N);
    private final KeyMapping floor = key("floor", InputConstants.KEY_Z);
    private final KeyMapping middle = key("middle", InputConstants.KEY_X);
    private final KeyMapping list = key("list", InputConstants.KEY_C);
    private final KeyMapping finish = key("finish", InputConstants.KEY_RETURN);
    /** The types that were placed last, the newest first. */
    @Getter
    private final List<DatapointType> recent = new ArrayList<>();
    /** The groups of the list that stay unfolded. What the build needs is one of them. */
    private final Set<String> unfolded = new HashSet<>(Set.of(DatapointsScreen.NEEDED));
    private boolean on;
    @Getter
    private Shape shape = Shape.POINT;
    /** The slot after the shapes. */
    private final ModelTool models = new ModelTool(this);
    private boolean modelsChosen;
    /** The spots clicked so far, for a shape that takes more than one. */
    private final List<Vec3> drawn = new ArrayList<>();
    /** What the next place is for: one that moves, or a copy. Null for a new datapoint. */
    private @Nullable DatapointDraft pending;
    private int request;
    /** What the last request was sent from. */
    private @Nullable DatapointScreen saving;
    private @Nullable FindChoices asked;
    private @Nullable Choices choices;
    /** The model whose animations are wanted. */
    private @Nullable String animated;
    /** Whether the next tick asks for them. Arrow keys can pass several models in one. */
    private boolean asksAnimations;
    private @Nullable ModelAnimations animations;

    private KeyMapping key(String name, int key) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.betterpvp-build." + name, key, category));
    }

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
            if (modelsChosen && models.isHolding()) {
                models.scroll(Minecraft.getInstance(), (int) Math.signum(amount));
            } else if (!modelsChosen || !models.scrollPlaced(Minecraft.getInstance(), (int) Math.signum(amount))) {
                choose(Math.floorMod(chosen() - (int) Math.signum(amount), DatapointBar.SLOTS));
            }
            return false;
        });
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, hotbar -> (graphics, delta) -> {
            if (isOn(Minecraft.getInstance())) {
                DatapointBar.extract(graphics, chosen(), label());
                DatapointBar.extractTools(graphics, models.isHolding() ? List.of(noclip, floor, middle, list, Minecraft.getInstance().options.keySwapOffhand)
                        : List.of(noclip, floor, middle, list));
            } else {
                hotbar.extractRenderState(graphics, delta);
            }
        });
    }

    private boolean isOn(Minecraft client) {
        return on && view.isShown(client);
    }

    private int chosen() {
        return modelsChosen ? DatapointBar.MODELS : shape.ordinal();
    }

    private Component label() {
        if (modelsChosen) {
            return models.label();
        }
        if (pending != null) {
            return Component.translatable("betterpvp-build.bar." + (pending.getId() == null ? "next" : "move"), view.nameOf(pending.toMessage()));
        }
        final Component name = Component.translatable("betterpvp-build.shape." + shape.name().toLowerCase(Locale.ROOT));
        return canFinish() ? Component.translatable("betterpvp-build.bar.finish", name, finish.getTranslatedKeyMessage()) : name;
    }

    private void readKeys(Minecraft client) {
        while (swap.consumeClick()) {
            on = !on && view.isShown(client);
            reset();
        }
        while (noclip.consumeClick()) {
            if (view.isShown(client)) {
                ClientPlayNetworking.send(BuildPayload.of(new Noclip(!NoclipMode.isOn())));
            }
        }
        if (!isOn(client)) {
            reset();
            // Pressed without the bar, they would all work at once when it shows
            Stream.of(floor, middle, list, finish).forEach(DatapointTools::forgetClicks);
            return;
        }
        while (floor.consumeClick()) {
            ClientPlayNetworking.send(BuildPayload.of(new Center(false)));
        }
        while (middle.consumeClick()) {
            ClientPlayNetworking.send(BuildPayload.of(new Center(true)));
        }
        while (list.consumeClick()) {
            client.gui.setScreen(new DatapointsScreen(this, unfolded));
        }
        while (client.options.keyPickItem.consumeClick()) {
            view.aimedAt(client).ifPresent(datapoint -> prepare(new DatapointDraft(datapoint, view.typeOf(datapoint)).copy(), datapoint.getYaw()));
        }
        for (int slot = 0; slot < client.options.keyHotbarSlots.length; slot++) {
            while (client.options.keyHotbarSlots[slot].consumeClick()) {
                if (slot < DatapointBar.SLOTS) {
                    choose(slot);
                }
                if (slot == DatapointBar.MODELS) {
                    models.pick(client);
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
        while (client.options.keySwapOffhand.consumeClick()) {
            models.settle(client);
        }
        forgetClicks(client.options.keyDrop);
    }

    private static void forgetClicks(KeyMapping key) {
        while (key.consumeClick()) {
            // Taking the click is all
        }
    }

    void clear() {
        on = false;
        saving = null;
        reset();
        models.clear();
        forgetChoices();
    }

    /** The server can know more by the time that a list opens again. */
    void forgetChoices() {
        asked = null;
        choices = null;
        animated = null;
        asksAnimations = false;
        animations = null;
    }

    private void reset() {
        drawn.clear();
        pending = null;
        models.drop();
    }

    private void choose(int index) {
        reset();
        modelsChosen = index == DatapointBar.MODELS;
        if (!modelsChosen) {
            shape = Shape.values()[index];
        }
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
        if (modelsChosen) {
            models.click(client);
            return;
        }
        drawn.add(spot(client));
        if (shape == Shape.POINT || shape == Shape.PERSPECTIVE || shape == Shape.BOX && drawn.size() == 2) {
            place(client);
        }
    }

    /** Opens the properties of a new datapoint. One that moves keeps what it has. */
    private void place(Minecraft client) {
        final DatapointDraft draft = pending == null ? new DatapointDraft(shape) : pending;
        final boolean faces = shape == Shape.PERSPECTIVE;
        draft.place(drawn.stream().map(at -> new Datapoint.Position(round(at.x), round(at.y), round(at.z))).toList(),
                faces ? client.player.getYRot() % 360 : 0, faces ? client.player.getXRot() : 0);
        final DatapointScreen screen = new DatapointScreen(this, draft);
        final boolean isNew = pending == null;
        reset();
        if (draft.getId() != null) {
            screen.save();
            return;
        }
        client.gui.setScreen(screen);
        if (isNew) {
            screen.pickType();
        }
    }

    private static double round(double coordinate) {
        return Math.round(coordinate * 1000) / 1000.0;
    }

    /** Takes back a click, or opens the datapoint that is aimed at. */
    private void useAt(Minecraft client) {
        if (!drawn.isEmpty()) {
            drawn.removeLast();
        } else if (pending != null) {
            pending = null;
        } else if (models.isHolding()) {
            models.drop();
        } else {
            view.aimedAt(client).ifPresent(datapoint -> client.gui.setScreen(new DatapointScreen(this, new DatapointDraft(datapoint, view.typeOf(datapoint)))));
        }
    }

    /** Shows what a click would do. */
    void tick(Minecraft client) {
        if (asksAnimations) {
            asksAnimations = false;
            ClientPlayNetworking.send(BuildPayload.of(new FindAnimations(animated)));
        }
        view.modelsShown = isOn(client) && modelsChosen;
        models.tick(client, view.modelsShown);
        if (!isOn(client) || client.gui.screen() != null) {
            view.marked = null;
            return;
        }
        view.marked = drawn.isEmpty() && pending == null && !models.isHolding() ? view.aimedAt(client).map(Datapoint::getId).orElse(null) : null;
        final List<Vec3> positions = Stream.concat(drawn.stream(), Stream.of(spot(client))).toList();
        if (shape != Shape.PERSPECTIVE && !modelsChosen) {
            view.preview(shape, positions);
        }
    }

    void move(DatapointDraft draft) {
        prepare(draft, draft.getYaw());
        Minecraft.getInstance().gui.setScreen(null);
    }

    /** Makes the next place one for this draft. */
    private void prepare(DatapointDraft draft, float yaw) {
        if (draft.isModel()) {
            choose(DatapointBar.MODELS);
            models.take(draft, yaw);
        } else {
            choose(draft.getShape().ordinal());
            pending = draft;
        }
    }

    /** Makes the next datapoint one of a type, in the shape that is chosen if it can have that. */
    void placeNext(DatapointType type) {
        final DatapointDraft draft = new DatapointDraft(type.getShapes().contains(shape) ? shape : type.getShapes().iterator().next());
        draft.become(type);
        move(draft);
    }

    void goTo(Datapoint datapoint) {
        Minecraft.getInstance().gui.setScreen(null);
        ClientPlayNetworking.send(BuildPayload.of(new GoTo(datapoint.getId())));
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

    /** Makes a model of a prop, or of every prop that can be one when there is no id. */
    void turnIntoModels(@Nullable String id) {
        Minecraft.getInstance().gui.setScreen(null);
        ClientPlayNetworking.send(BuildPayload.of(new TurnIntoModels(id)));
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
            models.refuse(screen.getDraft());
            // It can have been saved without a screen, after a move
            if (client.gui.screen() == null) {
                client.gui.setScreen(screen);
            } else if (client.gui.screen() != screen) {
                client.player.sendSystemMessage(Component.literal(answer.getProblem()).withColor(PanelScreen.ORANGE));
            }
            return;
        }
        models.accept(screen.getDraft());
        if (client.gui.screen() == screen || client.gui.screen() instanceof PickScreen pick && pick.getParent() == screen) {
            client.gui.setScreen(null);
        }
    }

    /** What a property can be. Empty until the server has answered, and then the list shows again. */
    Choices choices(DatapointType type, DatapointProperty property, String search) {
        return knownChoices(type, property, search).orElseGet(() -> new Choices(type.getId(), property.getKey(), search, 0, List.of()));
    }

    Optional<Choices> knownChoices(DatapointType type, DatapointProperty property, String search) {
        final FindChoices wanted = new FindChoices(type.getId(), property.getKey(), search);
        if (choices != null && new FindChoices(choices.getDatapointType(), choices.getProperty(), choices.getSearch()).equals(wanted)) {
            return Optional.of(choices);
        }
        if (!wanted.equals(asked)) {
            asked = wanted;
            ClientPlayNetworking.send(BuildPayload.of(wanted));
        }
        return Optional.empty();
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
        } else if (Minecraft.getInstance().gui.screen() instanceof ModelScreen screen) {
            screen.show();
        }
    }

    /** The animations of a model. Empty until the server has answered, and then the list shows again. */
    List<String> animationsOf(String model) {
        if (knowsAnimationsOf(model)) {
            // An answer for another one that is still on its way would take their place
            animated = model;
            asksAnimations = false;
            return animations.getAnimations();
        }
        if (!model.equals(animated)) {
            animated = model;
            asksAnimations = true;
        }
        return List.of();
    }

    boolean knowsAnimationsOf(String model) {
        return animations != null && animations.getModel().equals(model);
    }

    void show(ModelAnimations sent) {
        // Someone who goes through the list fast is past the ones before
        if (!Objects.equals(sent.getModel(), animated) || sent.getAnimations() == null || sent.getAnimations().stream().anyMatch(Objects::isNull)) {
            return;
        }
        animations = sent;
        if (Minecraft.getInstance().gui.screen() instanceof PickScreen screen) {
            screen.show();
        } else if (Minecraft.getInstance().gui.screen() instanceof ModelScreen screen) {
            screen.show();
        }
    }
}
