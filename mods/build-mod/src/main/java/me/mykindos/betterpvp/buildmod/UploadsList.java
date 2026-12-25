package me.mykindos.betterpvp.buildmod;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The rows of {@link UploadsScreen}: the player's files that are still on their way, then everything that was uploaded. */
final class UploadsList extends IronList<UploadsList.UploadRow> {

    private static final int BUTTON = 0xFF4A3F38;
    private static final int PROBLEM = 0xFFE8963C;

    private final Consumer<Uploads.Upload> load;
    private final ItemStack world = new ItemStack(Items.GRASS_BLOCK);
    private final ItemStack schematic = new ItemStack(Items.STRUCTURE_BLOCK);

    UploadsList(Minecraft client, int x, int y, int width, int height, Consumer<Uploads.Upload> load) {
        super(client, x, y, width, height);
        this.load = load;
    }

    void show(List<OutgoingFile> files, List<Uploads.Upload> uploads) {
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
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked) {
            final Component text = file.getProblem() == null ? file.getProgress() : file.getProblem();
            final int textX = right - 6 - minecraft.font.width(text);
            graphics.text(minecraft.font, text, textX, textY, file.getProblem() == null ? PanelScreen.GRAY : PROBLEM);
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
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked) {
            final boolean isWorld = Uploads.Upload.WORLD.equals(upload.getKind());
            final Component action = Component.translatable("betterpvp-build.uploads." + (isWorld ? "visit" : "load"));
            final int buttonX = right - 14 - Math.max(40, minecraft.font.width(action));
            graphics.fill(buttonX, getY() + 2, right - 2, getY() + ROW - 5, PanelScreen.EDGE);
            graphics.fill(buttonX + 1, getY() + 3, right - 3, getY() + ROW - 6, marked ? PanelScreen.IRON : BUTTON);
            graphics.centeredText(minecraft.font, action, (buttonX + right - 2) / 2, textY, PanelScreen.WHITE);
            final String size = sizeOf(upload.getSize());
            final int nameEnd = Math.min(getX() + 24 + minecraft.font.width(upload.getName()), buttonX - 14 - minecraft.font.width(size));
            extractName(graphics, isWorld, upload.getName(), nameEnd, textY);
            graphics.text(minecraft.font, size, nameEnd + 7, textY, PanelScreen.GRAY);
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
