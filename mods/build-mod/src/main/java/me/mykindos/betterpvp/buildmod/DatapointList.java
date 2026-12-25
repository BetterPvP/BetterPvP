package me.mykindos.betterpvp.buildmod;

import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.MissingModel;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** What a place needs, in {@link PublishScreen}, after the models that nobody would see. */
final class DatapointList extends IronList<DatapointList.PointRow> {

    DatapointList(Minecraft client, int x, int y, int width, int height) {
        super(client, x, y, width, height);
    }

    void show(List<MissingModel> models, List<PublishOptions.Datapoint> datapoints) {
        replaceEntries(Stream.concat(models.stream().map(model -> new PointRow(model.getName(), "model." + model.getReason(), false)),
                datapoints.stream().map(datapoint -> new PointRow(datapoint.getName(), "publish." + (datapoint.isPlaced() ? "placed" : "missing"),
                        datapoint.isPlaced()))).toList());
    }

    @RequiredArgsConstructor
    final class PointRow extends IronList<PointRow>.Row {

        private final String name;
        private final String state;
        private final boolean fine;

        @Override
        boolean isUsable() {
            return false;
        }

        @Override
        void use() {
            // It only shows how it is
        }

        @Override
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
            final Component shown = Component.translatable("betterpvp-build." + state);
            graphics.text(minecraft.font, name, getX() + 7, textY, PanelScreen.WHITE);
            graphics.text(minecraft.font, shown, right - 7 - minecraft.font.width(shown), textY, fine ? PanelScreen.GREEN : PanelScreen.ORANGE);
        }

        @Override
        public Component getNarration() {
            return Component.literal(name);
        }
    }
}
