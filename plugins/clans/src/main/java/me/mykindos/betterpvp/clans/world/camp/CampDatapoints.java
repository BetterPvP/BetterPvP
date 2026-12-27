package me.mykindos.betterpvp.clans.world.camp;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.clans.world.camp.hall.Steward;
import me.mykindos.betterpvp.clans.world.camp.protection.CampGrounds;
import me.mykindos.betterpvp.clans.world.camp.resource.ResourceChests;
import me.mykindos.betterpvp.clans.world.camp.settler.CampSettlers;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.DockArrivals;
import me.mykindos.betterpvp.clans.world.camp.structure.StartingCamp;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;

import java.util.List;

/** What a camp and the structures in it are built around. */
@UtilityClass
public class CampDatapoints {

    public static final DatapointType START = DatapointType.builder().id("camp_start").name("Structure spot").group("Camps").icon("campfire")
            .shape(Shape.PERSPECTIVE).region(StartingCamp.MARKER)
            .property(DatapointProperty.choice("structure", "Structure", "What a new camp starts with here",
                    "great_hall", "barracks", "dock", "workshop", "storehouse", "carpenter", "training_grounds", "fishery",
                    "granary", "mill", "tannery", "trade_post", "forge", "treasury", "armory", "banner_stand", "waystone",
                    "war_table", "auction_house", "watchtower", "shrine").require().withStructure("camps/*_1")).build();

    /** Marked in the structures' builds and read by nothing. A type keeps its name and shape in the build mod. */
    public static final DatapointType UPGRADE = DatapointType.builder().id("upgrade_spot").name("Upgrade spot").group("Camps").icon("netherite_upgrade_smithing_template")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region("upgrade:").regionProperty("upgrade").unturned(true)
            .property(DatapointProperty.choice("upgrade", "Upgrade", "Whose build is placed here",
                    "standing_orders", "guest_quarters", "camp_ledger", "rival_board", "deputy_steward", "prosperity_breakdown",
                    "great_bell", "supply_crate", "infirmary_cot", "casualty_board", "muster_roll", "second_door",
                    "harbourmaster", "salvage_bin", "build_queue", "rush_order", "job_board", "surveyors_table",
                    "crew_report", "sorting_table", "tally_board", "rank_lockbox", "item_finder", "remote_access").require().withStructure("camps/upgrades/*")).build();

    public static final DatapointType RESPAWN = DatapointType.builder().id("respawn").name("Respawn point").group("Camps").icon("totem_of_undying").viewpoint(true)
            .shape(Shape.PERSPECTIVE).shape(Shape.POINT).region(CampRespawn.MARKER).build();

    public static final DatapointType STEWARD = DatapointType.builder().id("steward").person(true).name("Steward").group("Camps").icon("writable_book")
            .shape(Shape.PERSPECTIVE).shape(Shape.POINT).region(Steward.POINT).build();

    public static final DatapointType SETTLER_HOME = DatapointType.builder().id("settler_home").name("Settler home").group("Camps").icon("oak_door")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region(CampSettlers.HOME_POINT).build();

    public static final DatapointType SETTLER_ARRIVAL = DatapointType.builder().id("settler_arrival").name("Settler arrival").group("Camps").icon("bundle")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region(DockArrivals.POINT).build();

    /** Marked in the Storehouse's builds and read by nothing. A type keeps its name and shape in the build mod. */
    public static final DatapointType ITEM_CHEST = DatapointType.builder().id("item_chest").name("Item chest").group("Camps").icon("chest_minecart")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region("item_chest").build();

    public static final DatapointType RESOURCE_CHEST = DatapointType.builder().id("resource_chest").name("Resource chest").group("Camps").icon("hopper_minecart")
            .shape(Shape.POINT).shape(Shape.PERSPECTIVE).region(ResourceChests.MARKER).build();

    public static final DatapointType FARM = DatapointType.builder().id("farm").name("Farm").group("Camps").icon("wheat")
            .shape(Shape.BOX).region(CampGrounds.FARM).build();

    public static final List<DatapointType> ALL = List.of(
            START, UPGRADE, RESPAWN, STEWARD, SETTLER_HOME, SETTLER_ARRIVAL, ITEM_CHEST, RESOURCE_CHEST, FARM);
}
