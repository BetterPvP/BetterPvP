package me.mykindos.betterpvp.buildmod.protocol;

import java.util.List;
import lombok.Value;

/** What the build the player is in can go live as, in answer to {@link Press#PUBLISH}. */
@Value
public class PublishOptions {

    String build;
    List<Place> places;
    /** It can't be published with any. */
    List<MissingModel> missingModels;

    @Value
    public static class Place {

        String name;
        /** The build that is live there now. */
        String live;
        List<Datapoint> datapoints;
    }

    /** One that the place can't do without. */
    @Value
    public static class Datapoint {

        String name;
        boolean placed;
    }
}
