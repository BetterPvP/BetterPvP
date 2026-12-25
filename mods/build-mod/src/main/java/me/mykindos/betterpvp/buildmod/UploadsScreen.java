package me.mykindos.betterpvp.buildmod;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import me.mykindos.betterpvp.buildmod.protocol.DeleteUpload;
import me.mykindos.betterpvp.buildmod.protocol.FindUploads;
import me.mykindos.betterpvp.buildmod.protocol.LoadUpload;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** Takes files and folders that are dropped on the game, and lists what was uploaded. */
final class UploadsScreen extends PanelScreen {

    private static final int ROW = 20;
    private static final int GAP = 6;
    private static final int BOX = 72;
    private static final int BOX_GAP = 10;
    private static final int DASH = 6;
    private static final int BOX_FILL = 0xFF0B0909;
    private static final int BOX_EDGE = 0xFFBE652C;

    private final Outbox outbox;
    private final ItemStack world = new ItemStack(Items.GRASS_BLOCK);
    private final ItemStack schematic = new ItemStack(Items.STRUCTURE_BLOCK);
    private List<Uploads.Upload> uploads = List.of();
    private boolean canDelete;
    private UploadsList list;
    /** Whether the computer has no window to pick files in. */
    private boolean noWindow;

    UploadsScreen(Outbox outbox) {
        super(Component.translatable("betterpvp-build.uploads.title"), 338, 312);
        this.outbox = outbox;
    }

    @Override
    protected void init() {
        super.init();
        final int x = left + PADDING;
        final int inside = panelWidth - 2 * PADDING;
        final int first = boxTop() + BOX + GAP + 3;
        final int last = top + panelHeight - PADDING - ROW;
        list = addRenderableWidget(new UploadsList(minecraft, x, first, inside, last - first - GAP, this::load, this::delete));
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.back"), button -> onClose())
                .bounds(x, last, inside, ROW).build());
        final int boxWidth = boxWidth();
        final int half = (boxWidth - 2 * GAP - 4) / 2;
        final int browse = boxTop() + BOX - ROW - GAP;
        addRenderableWidget(Button.builder(Component.translatable("betterpvp-build.uploads.folder"), button -> FileWindow.folder(sameServer()))
                .bounds(x + GAP, browse, half, ROW).build());
        addRenderableWidget(Button.builder(Component.literal(".zip…"), button -> FileWindow.files("zip", sameServer()))
                .bounds(x + boxWidth - GAP - half, browse, half, ROW).build());
        addRenderableWidget(Button.builder(Component.literal(".schem…"), button -> FileWindow.files("schem;schematic", sameServer()))
                .bounds(x + inside - boxWidth + GAP, browse, boxWidth - 2 * GAP, ROW).build());
        // What was there before, until the server answers
        if (!uploads.isEmpty()) {
            refresh();
        }
        find();
    }

    private int boxWidth() {
        return (panelWidth - 2 * PADDING - BOX_GAP) / 2;
    }

    private int boxTop() {
        return top + HEADER + 9;
    }

    /** The game goes on while the window is open, so the player can be on another server when they pick something. */
    private Consumer<@Nullable List<Path>> sameServer() {
        final ClientPacketListener connection = minecraft.getConnection();
        return files -> {
            if (minecraft.getConnection() == connection) {
                pick(files);
            }
        };
    }

    /** Null when there is no window to pick in. */
    void pick(@Nullable List<Path> files) {
        noWindow = files == null;
        if (files != null) {
            onFilesDrop(files);
        }
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        outbox.add(files);
        refresh();
    }

    void find() {
        ClientPlayNetworking.send(BuildPayload.of(new FindUploads()));
    }

    /** Any server can send a list, and a broken one would crash the game. */
    void show(Uploads message) {
        if (message.getUploads() != null && message.getUploads().stream().allMatch(upload ->
                upload != null && upload.getId() != null && upload.getName() != null)) {
            uploads = message.getUploads();
            canDelete = message.isCanDelete();
            refresh();
        }
    }

    /** Shows the files that are on their way now. */
    void refresh() {
        list.show(outbox.getFiles(), uploads, canDelete);
    }

    private void load(Uploads.Upload upload) {
        onClose();
        ClientPlayNetworking.send(BuildPayload.of(new LoadUpload(upload.getId())));
    }

    /** Asks first, since it is gone for everyone. */
    private void delete(Uploads.Upload upload) {
        minecraft.gui.setScreen(new ConfirmScreen(sure -> {
            minecraft.gui.setScreen(this);
            if (sure) {
                ClientPlayNetworking.send(BuildPayload.of(new DeleteUpload(upload.getId())));
            }
        }, Component.translatable("betterpvp-build.uploads.delete", upload.getName()),
                Component.translatable("betterpvp-build.uploads.delete.everyone"),
                Component.translatable("betterpvp-build.uploads.delete.yes"), Component.translatable("betterpvp-build.cancel")));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        final int boxWidth = boxWidth();
        box(graphics, left + PADDING, boxWidth, world, "betterpvp-build.uploads.drop-world");
        box(graphics, left + panelWidth - PADDING - boxWidth, boxWidth, schematic, "betterpvp-build.uploads.drop-schematic");
    }

    /** Dropping works anywhere on the screen. */
    private void box(GuiGraphicsExtractor graphics, int x, int boxWidth, ItemStack icon, String title) {
        final int right = x + boxWidth;
        final int y = boxTop();
        final int bottom = y + BOX;
        final int middle = x + boxWidth / 2;
        graphics.fill(x, y, right, bottom, BOX_FILL);
        for (int dash = x; dash < right; dash += 2 * DASH) {
            graphics.fill(dash, y, Math.min(right, dash + DASH), y + 1, BOX_EDGE);
            graphics.fill(dash, bottom - 1, Math.min(right, dash + DASH), bottom, BOX_EDGE);
        }
        for (int dash = y; dash < bottom; dash += 2 * DASH) {
            graphics.fill(x, dash, x + 1, Math.min(bottom, dash + DASH), BOX_EDGE);
            graphics.fill(right - 1, dash, right, Math.min(bottom, dash + DASH), BOX_EDGE);
        }
        graphics.fakeItem(icon, middle - 8, y + 8);
        graphics.centeredText(font, Component.translatable(title), middle, y + 31, noWindow ? ORANGE : WHITE);
    }
}
