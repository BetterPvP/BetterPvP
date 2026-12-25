package me.mykindos.betterpvp.buildmod;

import java.util.List;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** What a place needs, in {@link PublishScreen}. */
final class DatapointList extends IronList<DatapointList.PointRow> {

    DatapointList(Minecraft client, int x, int y, int width, int height) {
        super(client, x, y, width, height);
    }

    void show(List<PublishOptions.Datapoint> datapoints) {
        replaceEntries(datapoints.stream().map(PointRow::new).toList());
    }

    @RequiredArgsConstructor
    final class PointRow extends IronList<PointRow>.Row {

        private final PublishOptions.Datapoint datapoint;

        @Override
        boolean isUsable() {
            return false;
        }

        @Override
        void use() {
            // It shows whether the datapoint is there
        }

        @Override
        void extractInside(GuiGraphicsExtractor graphics, int right, int textY, boolean marked, int mouseX) {
            final Component state = Component.translatable("betterpvp-build.publish." + (datapoint.isPlaced() ? "placed" : "missing"));
            graphics.text(minecraft.font, datapoint.getName(), getX() + 7, textY, PanelScreen.WHITE);
            graphics.text(minecraft.font, state, right - 7 - minecraft.font.width(state), textY,
                    datapoint.isPlaced() ? PanelScreen.GREEN : PanelScreen.ORANGE);
        }

        @Override
        public Component getNarration() {
            return Component.literal(datapoint.getName());
        }
    }
}
