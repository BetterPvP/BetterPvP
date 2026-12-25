package me.mykindos.betterpvp.clans;

import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.clans.clans.map.MapDatapoints;
import me.mykindos.betterpvp.clans.clans.zone.ZoneDatapoints;
import me.mykindos.betterpvp.clans.scene.SceneDatapoints;
import me.mykindos.betterpvp.clans.world.camp.CampDatapoints;
import me.mykindos.betterpvp.clans.world.model.HarbourDatapoints;
import me.mykindos.betterpvp.clans.world.props.PropDatapoints;
import me.mykindos.betterpvp.clans.world.residents.ResidentDatapoints;
import me.mykindos.betterpvp.clans.world.resource.ResourceDatapoints;
import me.mykindos.betterpvp.clans.world.ship.ShipDatapoints;
import me.mykindos.betterpvp.clans.world.terrain.TerrainDatapoints;
import me.mykindos.betterpvp.clans.world.veloran.gateway.GatewayDatapoints;
import me.mykindos.betterpvp.datapoint.DatapointType;

import java.util.List;
import java.util.stream.Stream;

/** Every type of datapoint that Clans reads. */
@UtilityClass
public class ClansDatapoints {

    public static final List<DatapointType> TYPES = Stream.of(ResidentDatapoints.ALL, List.of(PropDatapoints.PROP), ShipDatapoints.ALL,
            CampDatapoints.ALL, ResourceDatapoints.ALL, List.of(ZoneDatapoints.ZONE, MapDatapoints.ICON), TerrainDatapoints.ALL,
            HarbourDatapoints.ALL, GatewayDatapoints.ALL, SceneDatapoints.ALL).flatMap(List::stream).toList();
}
