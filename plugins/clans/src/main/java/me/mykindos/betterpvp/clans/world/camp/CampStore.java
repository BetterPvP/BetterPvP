package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.writer.ClanWritingModule;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.storage.SiteRecord;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import me.mykindos.betterpvp.core.world.site.storage.StaleSiteRecordException;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads and writes camp records, through whatever {@link SiteStorage} is bound.
 * <p>
 * A record is held for as long as the clan is around, because the questions asked of it come from the main thread
 * while a world is being opened and cannot wait on a store that may be another machine away. Each {@link #load(long)}
 * checks the stored version and reads the record again when it moved on, so a camp opened here starts from what was
 * last written anywhere. Writing is never waited on.
 * <p>
 * Each record is written at the version it was read at, one write at a time per clan, so a record some other server
 * has written since is refused rather than overwritten. A refused record is read again, so this server holds what the
 * other one wrote and its next write lands on top of it. The server hosting the camp is the exception: its open camp is
 * the camp, so it writes over the newer record instead of losing its own changes.
 */
@Singleton
@CustomLog
public class CampStore {

    private final SiteStorage storage;
    private final SiteInstances instances;
    private final Map<Long, Camp> records = new ConcurrentHashMap<>();
    private final Map<Long, Long> versions = new ConcurrentHashMap<>();
    private final Map<Long, CompletableFuture<Void>> writing = new ConcurrentHashMap<>();
    private final Set<Long> changed = ConcurrentHashMap.newKeySet();
    private final boolean networked;

    @Inject
    CampStore(@NotNull SiteStorage storage, @NotNull SiteInstances instances, @NotNull RoleGate roles) {
        this.storage = storage;
        this.instances = instances;
        this.networked = ClanWritingModule.networked(roles.getRole());
    }

    /**
     * Whether this server hosts the clan's camp, its world open or opening here. Only the host changes and writes a
     * camp's record, since a copy anywhere else would race it and lose what the host wrote.
     */
    public boolean hostedHere(long clanId) {
        return !instances.forKey(Camps.keyFor(clanId)).isEmpty();
    }

    /**
     * Reads a clan's camp, or makes an empty one for a clan that has never had a camp before, and fails when the record
     * cannot be read. Reading is what puts it within reach of {@link #cached(long)}, so anything that will need it
     * should ask well before it does.
     * <p>
     * A camp read before is read again when another server has written it since, which only its version needs to say.
     * Members join every server, so most loads find nothing new. The newer record replaces the held one only while this
     * server has nothing of its own still to write, since that would be lost.
     */
    public @NotNull CompletableFuture<Camp> load(long clanId) {
        final Long held = records.containsKey(clanId) ? versions.get(clanId) : null;
        if (held == null) {
            return read(clanId);
        }
        return storage.version(Camps.keyFor(clanId))
                .whenComplete((stored, ex) -> {
                    if (ex != null) {
                        log.error("Could not read the camp record version for clan {}", clanId, ex).submit();
                    }
                })
                .thenCompose(stored -> {
                    final Camp camp = records.get(clanId);
                    if (camp == null || (stored > held && !writingOwnChanges(clanId))) {
                        return read(clanId);
                    }
                    return CompletableFuture.completedFuture(camp);
                });
    }

    private @NotNull CompletableFuture<Camp> read(long clanId) {
        return storage.read(Camps.keyFor(clanId))
                .thenApply(found -> {
                    final Optional<Camp> camp = found.map(record -> record.as(Camp.class));
                    final long version = found.map(SiteRecord::getVersion).orElse(0L);
                    final Long held = versions.putIfAbsent(clanId, version);
                    if (held != null && version > held && camp.isPresent() && !writingOwnChanges(clanId)) {
                        records.put(clanId, camp.get());
                        versions.put(clanId, version);
                    }
                    return camp;
                })
                .whenComplete((found, ex) -> {
                    if (ex != null) {
                        // Nothing is held in its place, so the next load reads it again and no camp opens empty
                        log.error("Could not read the camp record for clan {}", clanId, ex).submit();
                    }
                })
                .thenApply(found -> records.computeIfAbsent(clanId, unused -> found.orElseGet(Camp::new)));
    }

    private boolean writingOwnChanges(long clanId) {
        final CompletableFuture<Void> write = writing.get(clanId);
        return changed.contains(clanId) || (write != null && !write.isDone());
    }

    /** A clan's camp as it was last read, or empty when it has not been read yet. */
    public @NotNull Optional<Camp> cached(long clanId) {
        return Optional.ofNullable(records.get(clanId));
    }

    /**
     * Notes that a clan's camp changed, so the next {@link #flush()} writes it down. On a network only the server
     * hosting the camp writes it, so a change anywhere else stays in this server's copy. The only server of a single
     * server setup has no host to race, and writes every change.
     */
    public void changed(long clanId) {
        if (networked && !hostedHere(clanId)) {
            return;
        }
        changed.add(clanId);
    }

    /** Writes every camp that changed since the last flush. */
    public @NotNull CompletableFuture<Void> flush() {
        final List<CompletableFuture<Void>> writes = new ArrayList<>();
        for (Long clanId : List.copyOf(changed)) {
            changed.remove(clanId);
            writes.add(save(clanId));
        }
        return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
    }

    /**
     * Writes what is held for a clan, and fails when it was not written, so a caller that lets go of the camp
     * afterwards keeps it instead. Does nothing for one that is not held at all.
     */
    public @NotNull CompletableFuture<Void> save(long clanId) {
        final Camp camp = records.get(clanId);
        if (camp == null) {
            return CompletableFuture.completedFuture(null);
        }

        changed.remove(clanId);
        final byte[] data;
        try {
            data = SiteStorage.MAPPER.writeValueAsBytes(camp);
        } catch (Exception ex) {
            log.error("Could not write the camp record for clan {}", clanId, ex).submit();
            changed.add(clanId);
            return CompletableFuture.failedFuture(ex);
        }

        return writing.compute(clanId, (id, previous) -> previous == null
                ? write(clanId, data)
                // A write that failed does not stop the next one, which carries the latest camp anyway
                : previous.handle((unused, ex) -> null).thenCompose(unused -> write(clanId, data)));
    }

    private @NotNull CompletableFuture<Void> write(long clanId, byte @NotNull [] data) {
        return write(clanId, data, true);
    }

    private @NotNull CompletableFuture<Void> write(long clanId, byte @NotNull [] data, boolean retry) {
        final Long version = versions.get(clanId);
        if (version == null) {
            log.warn("Not writing the camp record for clan {}, it was never read", clanId).submit();
            return CompletableFuture.failedFuture(new IllegalStateException("The camp record for clan " + clanId
                    + " was never read"));
        }

        return storage.write(Camps.keyFor(clanId), data, version)
                .thenAccept(written -> versions.replace(clanId, version, written))
                .exceptionallyCompose(ex -> {
                    if (ex.getCause() instanceof StaleSiteRecordException && hostedHere(clanId)) {
                        // The host's open camp is the camp. Reading the record over it would lose what changed here
                        if (retry) {
                            log.warn("The camp record for clan {} was written elsewhere while hosted here. Writing this server's over it",
                                    clanId).submit();
                            return storedVersion(clanId).thenCompose(unused -> write(clanId, data, false));
                        }
                        changed.add(clanId);
                        return CompletableFuture.failedFuture(ex);
                    }
                    if (ex.getCause() instanceof StaleSiteRecordException) {
                        log.warn("Not writing the camp record for clan {}, it was written elsewhere since. Reading it again",
                                clanId).submit();
                        return reread(clanId).thenCompose(unused -> CompletableFuture.failedFuture(ex));
                    }
                    log.error("Could not write the camp record for clan {}", clanId, ex).submit();
                    // The next flush tries again
                    changed.add(clanId);
                    return CompletableFuture.failedFuture(ex);
                });
    }

    /** Takes the stored record's version without its contents, so the next write lands on top of it. */
    private @NotNull CompletableFuture<Void> storedVersion(long clanId) {
        return storage.version(Camps.keyFor(clanId))
                .thenAccept(stored -> versions.computeIfPresent(clanId, (id, held) -> stored));
    }

    private @NotNull CompletableFuture<Void> reread(long clanId) {
        return storage.read(Camps.keyFor(clanId))
                .thenAccept(found -> found.ifPresent(record -> {
                    if (records.containsKey(clanId)) {
                        records.put(clanId, record.as(Camp.class));
                        versions.put(clanId, record.getVersion());
                    }
                }))
                .exceptionally(ex -> {
                    log.error("Could not read the camp record for clan {} again", clanId, ex).submit();
                    return null;
                });
    }

    /** Throws a camp away for good, for a clan that no longer exists. */
    public void delete(long clanId) {
        records.remove(clanId);
        versions.remove(clanId);
        writing.remove(clanId);
        changed.remove(clanId);
        storage.delete(Camps.keyFor(clanId)).exceptionally(ex -> {
            log.error("Could not delete the camp record for clan {}", clanId, ex).submit();
            return null;
        });
    }

    /** Drops what is held in memory without touching the store. */
    public void forget(long clanId) {
        records.remove(clanId);
        versions.remove(clanId);
    }
}
