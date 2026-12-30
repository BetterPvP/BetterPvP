package me.mykindos.betterpvp.network.protocol;

/**
 * Asking the Placement service which server hosts a site.
 * <p>
 * A request on topic {@link #PLACE} carries {@link #SITE}, {@link #OWNER} (0 for none), {@link #OWNED} and
 * {@link #ASKER}. Placement answers with {@link #SERVER} and {@link #OUTCOME}, or with outcome {@link #UNAVAILABLE}
 * and a {@link #REASON}. Only Placement answers this topic.
 * <p>
 * An owned site is held by a lease in {@link DirectoryKeys#leases}, keyed by {@link DirectoryKeys#site}, so the same
 * site never opens on two servers. A site that is not owned gets a server for one new instance and no lease.
 * <p>
 * A request on topic {@link #RELEASE} carries {@link #SITE}, {@link #OWNER} and {@link #SERVER}, sent by a host that is
 * draining once it has saved the site. The lease is dropped if it still names that server, and the server is given
 * nothing new while it drains. Placement answers with outcome {@link #RELEASED}.
 * <p>
 * A request on topic {@link #JOIN} carries {@link #PLAYER} and {@link #ASKER}, sent by a proxy for a player who has
 * just connected to the network. A player in a clan is placed in their camp, and anyone else at Spawn. Placement
 * answers as for {@link #PLACE} and adds the {@link #SITE} it chose, having recorded an arrival in
 * {@link DirectoryKeys#arrivals} so the server puts the player into that site.
 * <p>
 * A request on topic {@link #PLACE_ROLE} carries {@link #ROLE} and {@link #ASKER}, sent by a draining server for players
 * who are in no site it can hand on. Placement answers as for {@link #PLACE} with a server of that role other than the
 * asker.
 * <p>
 * A request on topic {@link #PREPARE} carries {@link #SITE}, sent when players set out for a site they will ask to be
 * placed at later. Placement starts a server for it where servers start on demand and none runs, and answers with
 * outcome {@link #PREPARED} either way. Nothing is reserved.
 * <p>
 * A request on topic {@link #ALLOCATE} carries {@link #SERVER} and {@link #ASKER}, sent when staff go to that server.
 * Placement allocates it, so it is never scaled down while they are on it, and answers with outcome
 * {@link #ALLOCATED} and the {@link #SERVER}, or {@link #UNAVAILABLE} and a {@link #REASON}.
 * <p>
 * Every server publishes topic {@link #LOAD} every {@link #LOAD_INTERVAL_SECONDS} seconds, carrying {@link #HEAP_USED}
 * and {@link #HEAP_MAX} in bytes and {@link #MSPT}. The heap is what is still in use after the last collection.
 * Placement sends no new players or sites to a server whose load is past its soft limit, and no players at all past its
 * hard limit.
 */
public final class PlacementMessages {

    public static final String PLACE = "placement.place";
    public static final String RELEASE = "placement.release";
    public static final String JOIN = "placement.join";
    public static final String ALLOCATE = "placement.allocate";
    public static final String PLACE_ROLE = "placement.role";
    public static final String PREPARE = "placement.prepare";

    public static final String SITE = "site";
    public static final String OWNER = "owner";
    public static final String OWNED = "owned";
    public static final String ASKER = "asker";
    public static final String PLAYER = "player";
    public static final String ROLE = "role";

    public static final String LOAD = "placement.load";
    public static final String HEAP_USED = "heap_used";
    public static final String HEAP_MAX = "heap_max";
    public static final String MSPT = "mspt";
    public static final int LOAD_INTERVAL_SECONDS = 5;

    public static final String SERVER = "server";
    public static final String OUTCOME = "outcome";
    public static final String REASON = "reason";
    /** Set to true on an {@link #UNAVAILABLE} answer when a server is starting for it, so it is worth asking again. */
    public static final String STARTING = "starting";
    /** How long to wait before asking again for a server that is starting, and when to give up on it. */
    public static final int STARTING_RETRY_MILLIS = 500;
    public static final int STARTING_LIMIT_SECONDS = 120;

    /** A live lease already names the host. */
    public static final String HOSTED = "hosted";
    /** A running server with free slots was chosen. */
    public static final String PLACED = "placed";
    /** No server had room, so a new one was allocated, or the named server is now allocated. */
    public static final String ALLOCATED = "allocated";
    /** The lease was dropped, or named another server and was left alone. */
    public static final String RELEASED = "released";
    /** Whatever could be started ahead of time has been. */
    public static final String PREPARED = "prepared";
    /** Nowhere could take it. */
    public static final String UNAVAILABLE = "unavailable";

    private PlacementMessages() {
    }
}
