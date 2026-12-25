package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The rows of {@link UploadsScreen}: the player's files that are still on their way, then everything that was uploaded. */
final class UploadsList extends IronList<UploadsList.UploadRow> {

    private static final int BUTTON = 0xFF4A3F38;
    private static final int DELETE = 18;

    private final Consumer<Uploads.Upload> load;
    private final Consumer<Uploads.Upload> delete;
    /** Without it the rows have no button for it. */
    private boolean canDelete;
    private final ItemStack world = new ItemStack(Items.GRASS_BLOCK);
    private final ItemStack schematic = new ItemStack(Items.STRUCTURE_BLOCK);

    UploadsList(Minecraft client, int x, int y, int width, int height, Consumer<Uploads.Upload> load,
                Consumer<Uploads.Upload> delete) {
        super(client, x, y, width, height);
        this.load = load;
        this.delete = delete;
    }

    void show(List<OutgoingFile> files, List<Uploads.Upload> uploads, boolean canDelete) {
        this.canDelete = canDelete;
        final double scrolled = scrollAmount();
        replaceEntries(Stream.concat(files.stream().map(FileRow::new), uploads.stream().map(KeptRow::new)).toList());
        setScrollAmount(scrolled);
        note = children().isEmpty() ? Component.translatable("betterpvp-build.uploads.none") : null;
    }

    abstract class UploadRow extends IronList<UploadRow>.Row {

        final void extractName(GuiGraphicsExtractor graphics, boolean isWorld, String name, int right, int textY) {
            graphics.fakeItem(isWorld ? world : schematic, getX() + 3, getY() + 2);
            graphics.text(minecraft.font, minecraft.font.plainSubstrByWidth(name, right - getX() - 24), getX() + 24, textY, PanelScreen.WHITE);
        }
    }

    @RequiredArgsConstructor
    private final class FileRow extends UploadRow {

        private final OutgoingFile file;

        @Override
        boolean isUsable() {
            return false;
        }

        @Override
        void use() {
            // It shows how the file is doing
        }

        @Override
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
            final Component text = file.getProblem() == null ? file.getProgress() : file.getProblem();
            final int textX = right - 6 - minecraft.font.width(text);
            graphics.text(minecraft.font, text, textX, textY, file.getProblem() == null ? PanelScreen.GRAY : PanelScreen.ORANGE);
            extractName(graphics, file.isWorld(), file.getName(), textX - 6, textY);
        }

        @Override
        public Component getNarration() {
            return Component.literal(file.getName());
        }
    }

    @RequiredArgsConstructor
    private final class KeptRow extends UploadRow {

        private final Uploads.Upload upload;

        @Override
        boolean isUsable() {
            return true;
        }

        @Override
        void use() {
            load.accept(upload);
        }

        @Override
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
            final boolean isWorld = Uploads.Upload.WORLD.equals(upload.getKind());
            final Component action = Component.translatable("betterpvp-build.uploads." + (isWorld ? "visit" : "load"));
            final int deleteX = deleteX();
            final int buttonX = deleteX - 14 - Math.max(40, minecraft.font.width(action));
            final boolean deleting = marked && isOnDelete(mouseX);
            button(graphics, buttonX, deleteX - 1, action, textY, marked && !deleting);
            if (canDelete) {
                button(graphics, deleteX, right - 2, Component.literal("x"), textY, deleting);
            }
            final String size = sizeOf(upload.getSize());
            final int nameEnd = Math.min(getX() + 24 + minecraft.font.width(upload.getName()), buttonX - 14 - minecraft.font.width(size));
            extractName(graphics, isWorld, upload.getName(), nameEnd, textY);
            graphics.text(minecraft.font, size, nameEnd + 7, textY, PanelScreen.GRAY);
        }

        private void button(GuiGraphicsExtractor graphics, int x, int end, Component text, int textY, boolean marked) {
            graphics.fill(x, getY() + 2, end, getY() + ROW - 5, PanelScreen.EDGE);
            graphics.fill(x + 1, getY() + 3, end - 1, getY() + ROW - 6, marked ? PanelScreen.IRON : BUTTON);
            graphics.centeredText(minecraft.font, text, (x + end) / 2, textY, PanelScreen.WHITE);
        }

        private int deleteX() {
            return getX() + getWidth() - 2 - (canDelete ? DELETE : -1);
        }

        private boolean isOnDelete(double mouseX) {
            return canDelete && mouseX >= deleteX();
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && isOnDelete(event.x())) {
                delete.accept(upload);
                return true;
            }
            return super.mouseClicked(event, doubled);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (canDelete && event.key() == InputConstants.KEY_DELETE) {
                delete.accept(upload);
                return true;
            }
            return super.keyPressed(event);
        }

        @Override
        public Component getNarration() {
            return Component.literal(upload.getName());
        }
    }

    private static String sizeOf(long bytes) {
        final long kilobytes = Math.max(1, bytes / 1024);
        return kilobytes < 1024 ? kilobytes + " KB" : kilobytes / 1024 + " MB";
    }
}
