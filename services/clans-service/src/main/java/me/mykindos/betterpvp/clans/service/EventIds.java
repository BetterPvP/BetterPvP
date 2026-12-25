package me.mykindos.betterpvp.clans.service;

/**
 * Snowflake ids for the clan events this service records, laid out like core's generator on the game servers: 41 bits
 * of milliseconds since 2020, 5 bits of season, 10 of server and 8 of sequence, so its ids sort by time with theirs.
 * The season and server bits hold their highest values, a slot a server reaches only by its name hashing there, and
 * then would also need the same millisecond and sequence to repeat an id. One replica runs at a time, so the sequence
 * keeps the service's own ids apart.
 */
final class EventIds {

    private static final long EPOCH = 1577836800000L;
    private static final long SLOT = (31L << 18) | (1023L << 8);
    private static final long MAX_SEQUENCE = 255;

    private long lastMillis = -1;
    private long sequence;

    synchronized long next() {
        long now = Math.max(System.currentTimeMillis(), lastMillis);
        if (now == lastMillis) {
            sequence = (sequence + 1) & MAX_SEQUENCE;
            if (sequence == 0) {
                now = lastMillis + 1;
            }
        } else {
            sequence = 0;
        }
        lastMillis = now;
        return ((now - EPOCH) << 23) | SLOT | sequence;
    }
}
