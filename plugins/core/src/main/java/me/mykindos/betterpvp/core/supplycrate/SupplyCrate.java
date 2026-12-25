package me.mykindos.betterpvp.core.supplycrate;

import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import lombok.AccessLevel;
import lombok.Getter;
import me.mykindos.betterpvp.core.combat.cause.EnvironmentalDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.loot.AwardStrategy;
import me.mykindos.betterpvp.core.loot.Loot;
import me.mykindos.betterpvp.core.loot.LootBundle;
import me.mykindos.betterpvp.core.loot.LootContext;
import me.mykindos.betterpvp.core.loot.LootSource;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.session.LootSession;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.projectile.Projectile;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Iterator;

@Getter
public class SupplyCrate extends Projectile {

    /** Crates fall from far above whoever called them. */
    private static final float VIEW_DISTANCE = 512;

    @Getter(AccessLevel.NONE)
    private final Models models;
    private ShownModel model;
    private final SupplyCrateType type;
    private LootBundle lootBundle;
    private final CrateAwardStrategy awardStrategy = new CrateAwardStrategy();
    private LootContext lootContext;

    /**
     * Captures the bundle's iterator on first award so the crate can drip-feed entries
     * later via {@link #awardNextLoot()}, routed through {@link AwardStrategy#awardSingle}
     * so {@link me.mykindos.betterpvp.core.loot.event.LootAwardedEvent} fires per entry.
     */
    private final class CrateAwardStrategy extends AwardStrategy {
        private Iterator<Loot<?, ?>> iterator;

        @Override
        public void award(LootBundle b) {
            this.iterator = b.iterator();
        }

        boolean hasNext() {
            return iterator != null && iterator.hasNext();
        }

        void awardNext(LootBundle b) {
            if (hasNext()) {
                awardSingle(b, iterator.next());
            }
        }
    }

    protected SupplyCrate(Models models, Player caller, Location location, SupplyCrateType type, long crateAliveTime) {
        super(caller, type.getSize(), location, crateAliveTime);
        this.type = type;
        this.models = models;
        this.model = show(type.getModelId());
    }

    private ShownModel show(String name) {
        final ShownModel shown = models.place(name, standing());
        shown.setSize((float) type.getSize());
        shown.setDistance(VIEW_DISTANCE);
        shown.getAnimations().play(Act.SPAWN.getPlay());
        shown.getAnimations().play(Act.IDLE.getPlay());
        return shown;
    }

    /** Every crate faces the same way, also after it landed, when the location no longer has the yaw of its caller. */
    private Location standing() {
        return new Location(location.getWorld(), location.getX(), location.getY() + 0.01, location.getZ());
    }

    @Override
    public boolean isExpired() {
        return (impacted && UtilTime.elapsed(impactTime, aliveTime)) || UtilTime.elapsed(creationTime, aliveTime * 10);
    }

    public boolean hasLoot() {
        return awardStrategy.hasNext();
    }

    /**
     * Awards the next loot entry through the strategy, which fires
     * {@link me.mykindos.betterpvp.core.loot.event.LootAwardedEvent} per entry.
     */
    public void awardNextLoot() {
        awardStrategy.awardNext(lootBundle);
    }

    @Override
    protected void onTick() {
        if (this.location.getChunk().isLoaded()) {
            this.location.getChunk().load();
        }

        this.model.setLocation(standing());
        if (!impacted) {
            Particle.CAMPFIRE_COSY_SMOKE.builder()
                    .count(2)
                    .location(lastLocation.clone().add(0, hitboxSize * 2, 0))
                    .offset(hitboxSize / 3, hitboxSize, hitboxSize / 3)
                    .speed(0.01)
                    .receivers(128)
                    .spawn();

            if (Bukkit.getCurrentTick() % 2 == 0) {
                new SoundEffect(Sound.BLOCK_PISTON_CONTRACT, 0.4f, 0.5f).play(location);
                new SoundEffect(Sound.BLOCK_PISTON_EXTEND, 0.4f, 0.5f).play(location);
                new SoundEffect(Sound.BLOCK_CHEST_CLOSE, 0.4f, 0.5f).play(location);
            }
            return;
        }

        if (Bukkit.getCurrentTick() % 30 == 0) {
            new SoundEffect(Sound.BLOCK_BEACON_ACTIVATE, 0.4f, 0.5f).play(location);

            // Particle walls every tick.
            final double half = hitboxSize / 2.0;
            final int density = 8; // points per edge per wall.

            Vector[] normals = {
                    new Vector(1, 0, 0),   // +X face
                    new Vector(-1, 0, 0),  // -X face
                    new Vector(0, 0, 1),   // +Z face
                    new Vector(0, 0, -1)   // -Z face
            };

            for (Vector normal : normals) {

                // Parallel axes defining the plane.
                Vector axis1 = new Vector(normal.getZ(), 0, -normal.getX()).normalize();
                Vector axis2 = new Vector(0, 1, 0);

                for (int i = 0; i <= density; i++) {
                    double a = ((double) i / density - 0.5) * hitboxSize;

                    for (int j = 0; j <= density; j++) {
                        double b = ((double) j / density - 0.5) * hitboxSize; // 2 because it's a radius

                        Vector point = location.clone().add(0, hitboxSize / 2, 0).toVector()
                                .add(normal.clone().multiply(half))
                                .add(axis1.clone().multiply(a))
                                .add(axis2.clone().multiply(b));

                        Particle.BLOCK_CRUMBLE.builder()
                                .count(1)
                                .data(Material.OAK_PLANKS.createBlockData())
                                .speed(0)
                                .location(point.toLocation(location.getWorld()))
                                .receivers(128)
                                .spawn();
                    }
                }
            }
        }
    }

    public void remove() {
        this.model.remove();
        new SoundEffect(Sound.BLOCK_TRIAL_SPAWNER_SPAWN_MOB, 0.4f, 1.3f).play(location);
        Particle.POOF.builder()
                .count(20)
                .location(location.add(0, this.hitboxSize, 0))
                .offset(hitboxSize, hitboxSize, hitboxSize)
                .speed(0.1)
                .receivers(60)
                .spawn();
    }

    @Override
    protected CollisionResult onCollide(RayTraceResult result) {
        // Squash entities
        if (result.getHitEntity() instanceof LivingEntity livingEntity) {
            new DamageEvent(livingEntity,
                    null,
                    null,
                    new EnvironmentalDamageCause(this.type.getDisplayName(), this.type.getDisplayName(), EntityDamageEvent.DamageCause.FALLING_BLOCK),
                    100,
                    this.type.getDisplayName()
            );
            return CollisionResult.CONTINUE;
        }
        return super.onCollide(result);
    }

    @Override
    protected void onImpact(Location location, RayTraceResult result) {
        redirect(new Vector());

        // The falling model makes way for a crate that can be opened
        this.model.remove();
        this.model = show("supply_crate");
        this.model.setClickable(true);

        // Award the loot and stop moving
        final LootTable lootTable = type.getLootTable();
        final LootSession session = LootSession.newSession(lootTable, Bukkit.getServer());
        final String typeSlug = this.type.getDisplayName().toLowerCase().replace(' ', '_');
        this.lootContext = new LootContext(session, this.location.clone().add(0, hitboxSize, 0),
                LootSource.of(this.type.getDisplayName(), "supply_crate:" + typeSlug))
                .withInput("player_count", Bukkit.getOnlinePlayers().size());
        this.lootBundle = lootTable.generateLoot(lootContext);
        this.lootBundle.setAwardStrategy(this.awardStrategy);
        this.lootBundle.award(); // strategy captures the iterator; no entries awarded yet

        // Sounds
        new SoundEffect(Sound.BLOCK_CHEST_LOCKED, 0.4f, 4.5f).play(location);
    }
}
