package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobType;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.mob.Mobs;
import me.mykindos.betterpvp.core.scene.SceneObject;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static dev.brauw.golem.api.mob.Parts.loot;

/** Owns settler bodies, which are mobs of Golem. They come from rosters, never from a command. */
@Singleton
public class SettlerFactory extends SceneObjectFactory {

    private static final String NAME = "settler";
    /** It drops nothing, also when staff kill it. */
    private static final MobType TYPE = MobType.of("core:" + NAME, EntityType.PIG).with(loot());
    /** In blocks, how long a way a settler can find. The longest ones lead across a camp. */
    private static final double PATH_RANGE = 48;

    private final Core core;
    private final Mobs mobs;

    @Inject
    SettlerFactory(@NotNull SceneObjectRegistry registry, @NotNull Core core, @NotNull Mobs mobs) {
        super(NAME, registry);
        this.core = core;
        this.mobs = mobs;
    }

    @Override
    public String[] getTypes() {
        return new String[0];
    }

    @Override
    public SceneObject spawnDefault(@NotNull Location location, @NotNull String type) {
        throw new UnsupportedOperationException("Settlers come from rosters, not from a command");
    }

    /**
     * Spawns a settler's body, which gets its moves from its {@link SettlerNPC}.
     *
     * @throws IllegalStateException when Golem's mobs are off on this server, or another plugin keeps it from spawning
     */
    @Override
    public Entity backingEntity(@NotNull Location location) {
        // Golem starts after Core
        if (!mobs.isRegistered(NAME)) {
            mobs.register(core, List.of(TYPE));
        }
        final org.bukkit.entity.Mob body = mobs.spawn(NAME, location, 1)
                .orElseThrow(() -> new IllegalStateException("Something kept a settler from spawning"))
                .getEntity();
        body.setInvulnerable(true);
        body.setCollidable(false);
        body.setInvisible(true);
        body.setSilent(true);
        body.getAttribute(Attribute.FOLLOW_RANGE).setBaseValue(PATH_RANGE);
        return body;
    }

    /** Gives Golem what settlers need to hold tools, which has to happen while Core enables. */
    public void installTools() {
        ToolHand.install(core.getDataFolder().toPath().resolveSibling("Golem"));
    }

    @NotNull Mob mob(@NotNull Entity body) {
        return mobs.find(body).orElseThrow();
    }
}
