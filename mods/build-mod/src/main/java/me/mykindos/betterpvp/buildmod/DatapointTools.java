package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.Center;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.DatapointAnswer;
import me.mykindos.betterpvp.buildmod.protocol.Effects;
import me.mykindos.betterpvp.buildmod.protocol.FindAnimations;
import me.mykindos.betterpvp.buildmod.protocol.FindChoices;
import me.mykindos.betterpvp.buildmod.protocol.GoTo;
import me.mykindos.betterpvp.buildmod.protocol.HideModels;
import me.mykindos.betterpvp.buildmod.protocol.ModelAnimations;
import me.mykindos.betterpvp.buildmod.protocol.Noclip;
import me.mykindos.betterpvp.buildmod.protocol.PutDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.RemoveDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.TurnIntoModels;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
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
import net.minecraft.world.item.ItemStack;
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

    @Getter
    private final DatapointView view;
    private final KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("betterpvp-build", "datapoints"));
    private final KeyMapping swap = key("bar", InputConstants.KEY_B);
    private final KeyMapping noclip = key("noclip", InputConstants.KEY_N);
    private final KeyMapping floor = key("floor", InputConstants.KEY_Z);
    private final KeyMapping middle = key("middle", InputConstants.KEY_X);
    private final KeyMapping list = key("list", InputConstants.KEY_C);
    private final KeyMapping hideModels = key("models", InputConstants.KEY_H);
    private final KeyMapping hideStructures = key("structures", InputConstants.KEY_J);
    private final KeyMapping finish = key("finish", InputConstants.KEY_RETURN);
    private final MapGround ground = new MapGround();
    @Getter
    private final ModelMotions motions = new ModelMotions();
    private boolean on;
    @Getter
    private Shape shape = Shape.POINT;
    /** The slot after the shapes. */
    private final ModelTool models = new ModelTool(this);
    private boolean modelsChosen;
    /** Whether the server hides the models of others from this player. */
    private boolean modelsHidden;
    /** The spots clicked so far, for a shape that takes more than one. */
    private final List<Datapoint.Position> drawn = new ArrayList<>();
    /** What a click places: one that moves, or one that every click copies. Null while no type is picked. */
    private @Nullable DatapointDraft hand;
    /** Which way it looks, unless the builder's own view counts. */
    private float yaw;
    private float pitch;
    private int request;
    /** What each request was sent from that the server hasn't answered. */
    private final Map<Integer, DatapointScreen> saving = new HashMap<>();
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
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
            if (view.isIn(level)) {
                ground.keep(level, chunk);
            }
        });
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
            } else if (hand != null && shape == Shape.PERSPECTIVE && !isFromView()) {
                yaw = ModelTool.turn(yaw, (int) Math.signum(amount));
            } else if (!modelsChosen || !models.scrollPlaced(Minecraft.getInstance(), (int) Math.signum(amount))) {
                choose(Math.floorMod(chosen() - (int) Math.signum(amount), DatapointBar.SLOTS));
            }
            return false;
        });
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, hotbar -> (graphics, delta) -> {
            if (isOn(Minecraft.getInstance())) {
                DatapointBar.extract(graphics, chosen(), label(), hand == null || hand.getType() == null ? ItemStack.EMPTY : TypeGrid.iconOf(hand.getType()));
                DatapointBar.extractTools(graphics, tools());
                DatapointBar.extractSwitches(graphics, List.of(new DatapointBar.Tool(hideModels, modelsHidden ? "models-off" : "models", !modelsHidden),
                        new DatapointBar.Tool(hideStructures, view.structuresHidden ? "structures-off" : "structures", !view.structuresHidden)));
            } else {
                hotbar.extractRenderState(graphics, delta);
            }
        });
    }

    private List<DatapointBar.Tool> tools() {
        final List<DatapointBar.Tool> tools = new ArrayList<>(List.of(new DatapointBar.Tool(noclip, "noclip", NoclipMode.isOn()), new DatapointBar.Tool(floor, "floor", false),
                new DatapointBar.Tool(middle, "mid", false), new DatapointBar.Tool(list, "list", false)));
        if (models.isHolding()) {
            tools.add(new DatapointBar.Tool(Minecraft.getInstance().options.keySwapOffhand, "edit", false));
        }
        return tools;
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
        final Component name;
        if (hand == null) {
            name = shapeName();
        } else if (hand.getId() != null) {
            name = Component.translatable("betterpvp-build.bar.move", view.nameOf(hand.toMessage()));
        } else {
            final Component type = hand.getType() == null ? Component.translatable("betterpvp-build.datapoint.no-type") : Component.literal(view.nameOf(hand.toMessage()));
            name = shape == Shape.PERSPECTIVE && !isFromView() ? Component.empty().append(type).append("  " + Math.round(yaw) + "°") : type;
        }
        return canFinish() ? Component.translatable("betterpvp-build.bar.finish", name, finish.getTranslatedKeyMessage()) : name;
    }

    private Component shapeName() {
        return Component.translatable("betterpvp-build.shape." + shape.name().toLowerCase(Locale.ROOT));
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
        while (hideModels.consumeClick()) {
            if (view.isShown(client)) {
                modelsHidden = !modelsHidden;
                ClientPlayNetworking.send(BuildPayload.of(new HideModels(modelsHidden)));
            }
        }
        while (hideStructures.consumeClick()) {
            view.structuresHidden = !view.structuresHidden;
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
            client.gui.setScreen(new DatapointsScreen(this, ground));
        }
        while (client.options.keyPickItem.consumeClick()) {
            view.aimedAt(client).ifPresent(datapoint -> prepare(new DatapointDraft(datapoint, view.typeOf(datapoint)).copy(), datapoint.getYaw(), datapoint.getPitch()));
        }
        for (int slot = 0; slot < client.options.keyHotbarSlots.length; slot++) {
            while (client.options.keyHotbarSlots[slot].consumeClick()) {
                if (slot >= DatapointBar.SLOTS) {
                    continue;
                }
                // The hand stays as it is until another type is picked
                if (slot != chosen()) {
                    choose(slot);
                }
                if (modelsChosen) {
                    models.pick(client);
                } else {
                    pickType(client);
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
        modelsHidden = false;
        view.structuresHidden = false;
        ground.clear();
        saving.clear();
        reset();
        models.clear();
        motions.clear();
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
        hand = null;
        models.drop();
    }

    private void choose(int index) {
        reset();
        modelsChosen = index == DatapointBar.MODELS;
        if (!modelsChosen) {
            shape = Shape.values()[index];
        }
    }

    private void pickType(Minecraft client) {
        final DatapointDraft draft = new DatapointDraft(shape);
        client.gui.setScreen(new TypeScreen(null, shapeName(), view.typesFor(shape).stream().filter(draft::canBecome).toList(), view.missing(), true, type -> {
            draft.become(type);
            prepare(draft, ModelTool.facing(client), 0);
            client.gui.setScreen(null);
        }));
    }

    /** Whether it goes where the builder stands, and looks the way they do. */
    private boolean isFromView() {
        return hand.getType() == null || hand.getType().isViewpoint();
    }

    private boolean canFinish() {
        return shape == Shape.PATH && drawn.size() >= 2 || shape == Shape.POLYGON && !drawn.isEmpty() && drawn.size() % 2 == 0;
    }

    /** What is aimed at, or where the player is when that is nothing. A box is made of blocks. */
    private Vec3 spot(Minecraft client) {
        if (shape == Shape.PERSPECTIVE) {
            return isFromView() ? client.player.position() : ModelTool.spot(client).map(at -> new Vec3(at.getX(), at.getY(), at.getZ())).orElse(client.player.position());
        }
        final HitResult hit = client.player.pick(REACH, 1, false);
        final boolean blocks = shape == Shape.BOX || shape == Shape.POLYGON;
        if (hit instanceof BlockHitResult block && hit.getType() != HitResult.Type.MISS) {
            return blocks ? Vec3.atLowerCornerOf(block.getBlockPos()) : hit.getLocation();
        }
        return blocks ? Vec3.atLowerCornerOf(client.player.blockPosition()) : client.player.position();
    }

    /** The next spot. Whoever stops there on a path faces the way the builder looks, but not at the ground. */
    private Datapoint.Position position(Minecraft client) {
        final Vec3 at = spot(client);
        return new Datapoint.Position(round(at.x), round(at.y), round(at.z), shape == Shape.PATH ? ModelTool.wrap(client.player.getYRot()) : 0, 0);
    }

    private void click(Minecraft client) {
        if (modelsChosen) {
            models.click(client);
            return;
        }
        if (hand == null) {
            pickType(client);
            return;
        }
        drawn.add(position(client));
        if (shape == Shape.POINT || shape == Shape.PERSPECTIVE || shape == Shape.BOX && drawn.size() == 2) {
            place(client);
        }
    }

    /** Places what is in the hand. A new one stays there for the next click, and its form only opens when something has to be filled in. */
    private void place(Minecraft client) {
        final DatapointDraft draft = hand.getId() == null ? hand.copy() : hand;
        place(client, draft, drawn);
        final DatapointScreen screen = new DatapointScreen(this, draft);
        drawn.clear();
        if (draft.getId() != null) {
            reset();
        }
        if (draft.getId() != null || draft.left() == 0) {
            screen.save();
        } else {
            client.gui.setScreen(screen);
        }
    }

    private void place(Minecraft client, DatapointDraft draft, List<Datapoint.Position> positions) {
        final boolean faces = shape == Shape.PERSPECTIVE;
        final boolean fromView = faces && isFromView();
        draft.place(List.copyOf(positions),
                fromView ? client.player.getYRot() % 360 : faces ? yaw : 0, fromView ? client.player.getXRot() : faces ? pitch : 0);
    }

    private static double round(double coordinate) {
        return Math.round(coordinate * 1000) / 1000.0;
    }

    /** Takes back a click, or opens the datapoint that is aimed at. */
    private void useAt(Minecraft client) {
        if (!drawn.isEmpty()) {
            drawn.removeLast();
        } else if (hand != null) {
            hand = null;
        } else if (models.isHolding()) {
            models.drop();
        } else {
            view.aimedAt(client).ifPresent(this::edit);
        }
    }

    /** Shows what a click would do. */
    void tick(Minecraft client) {
        if (asksAnimations) {
            asksAnimations = false;
            ClientPlayNetworking.send(BuildPayload.of(new FindAnimations(animated)));
        }
        view.preview(null);
        view.modelsHidden = modelsHidden;
        view.modelsShown = isOn(client) && modelsChosen;
        models.tick(client, view.modelsShown);
        if (!isOn(client) || client.gui.screen() != null) {
            view.marked = null;
            return;
        }
        view.marked = drawn.isEmpty() && hand == null && !models.isHolding() ? view.aimedAt(client).map(Datapoint::getId).orElse(null) : null;
        // Someone would stand inside what is placed where they are
        if (hand == null || shape == Shape.PERSPECTIVE && isFromView()) {
            return;
        }
        final DatapointDraft next = hand.copy();
        place(client, next, Stream.concat(drawn.stream(), Stream.of(position(client))).toList());
        view.preview(next.toMessage());
    }

    void move(DatapointDraft draft) {
        prepare(draft, draft.getYaw(), draft.getPitch());
        Minecraft.getInstance().gui.setScreen(null);
    }

    /** Makes the next place one for this draft. */
    private void prepare(DatapointDraft draft, float yaw, float pitch) {
        if (draft.isModel()) {
            choose(DatapointBar.MODELS);
            models.take(draft, yaw);
        } else {
            choose(draft.getShape().ordinal());
            hand = draft;
            this.yaw = ModelTool.wrap(yaw);
            this.pitch = pitch;
        }
    }

    /** Makes the next datapoint one of a type, in the shape that is chosen if it can have that. */
    void placeNext(DatapointType type) {
        final DatapointDraft draft = new DatapointDraft(type.getShapes().contains(shape) ? shape : type.getShapes().iterator().next());
        draft.become(type);
        prepare(draft, ModelTool.facing(Minecraft.getInstance()), 0);
        Minecraft.getInstance().gui.setScreen(null);
    }

    void edit(Datapoint datapoint) {
        Minecraft.getInstance().gui.setScreen(new DatapointScreen(this, new DatapointDraft(datapoint, view.typeOf(datapoint))));
    }

    void goTo(Datapoint datapoint) {
        Minecraft.getInstance().gui.setScreen(null);
        ClientPlayNetworking.send(BuildPayload.of(new GoTo(datapoint.getId())));
    }

    void save(DatapointScreen screen, DatapointDraft draft) {
        saving.put(++request, screen);
        final BuildPayload message = BuildPayload.of(new PutDatapoint(request, draft.toMessage()));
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
        final DatapointScreen screen = saving.remove(answer.getRequest());
        if (screen == null) {
            return;
        }
        final Minecraft client = Minecraft.getInstance();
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
        if (client.gui.screen() == screen || client.gui.screen() instanceof PickScreen pick && pick.getParent() == screen
                || client.gui.screen() instanceof TypeScreen types && types.getParent() == screen) {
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
        } else if (Minecraft.getInstance().gui.screen() instanceof ModelsScreen screen) {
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

    void show(Effects effects) {
        motions.show(effects);
        if (Minecraft.getInstance().gui.screen() instanceof ModelsScreen screen) {
            screen.show();
        }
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
        } else if (Minecraft.getInstance().gui.screen() instanceof ModelsScreen screen) {
            screen.show();
        }
    }
}
