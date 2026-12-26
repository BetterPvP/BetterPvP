package me.mykindos.betterpvp.shops.npc;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointProperty.Kind;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

import java.util.List;

/** Every type of datapoint that Shops reads. */
@UtilityClass
public class ShopDatapoints {

    static final List<String> KEEPERS = List.of("fisherman", "resource_merchant", "blacksmith", "block_merchant", "farmer",
            "lumberjack", "auctioneer", "attuner", "reforger");

    public static final List<DatapointType> TYPES = List.of(DatapointType.builder().id("shopkeeper").person(true).name("Shopkeeper").group("General").icon("emerald")
            .shape(Shape.PERSPECTIVE).region("shops:").regionProperty("shop")
            .property(DatapointProperty.of("shop", Kind.CHOICE, "Shop", "Who stands here").withChoices(KEEPERS).require()).build());
}
