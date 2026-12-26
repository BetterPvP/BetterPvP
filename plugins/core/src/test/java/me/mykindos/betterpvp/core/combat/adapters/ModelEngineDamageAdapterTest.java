package me.mykindos.betterpvp.core.combat.adapters;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.nms.entity.HitboxEntity;
import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.mobs.ActiveMob;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A mob with a Golem model is its own hitbox. One with a ModelEngine model has an extra entity for each hitbox.
 */
@DisplayName("Hits with both model plugins on one server")
class ModelEngineDamageAdapterTest {

    private final MockedStatic<ModelEngineAPI> modelEngine = mockStatic(ModelEngineAPI.class, RETURNS_DEEP_STUBS);
    private final MockedStatic<MythicBukkit> mythic = mockStatic(MythicBukkit.class, RETURNS_DEEP_STUBS);
    private final ModelEngineDamageAdapter adapter = new ModelEngineDamageAdapter();
    private final LivingEntity golemMob = mock(LivingEntity.class);
    private final LivingEntity mythicMob = mock(LivingEntity.class);
    private final LivingEntity hitbox = mock(LivingEntity.class);
    private final LivingEntity otherHitbox = mock(LivingEntity.class);

    @BeforeEach
    void setUp() {
        when(mythicMob.getName()).thenReturn("Knight");
        final ActiveMob mob = mock(ActiveMob.class, RETURNS_DEEP_STUBS);
        when(mob.getEntity().getBukkitEntity()).thenReturn(mythicMob);
        final var bukkit = MythicBukkit.inst().getAPIHelper();
        when(bukkit.getMythicMobInstance(golemMob)).thenReturn(null);
        final var handler = ModelEngineAPI.getNMSHandler().getEntityHandler();
        when(handler.castHitbox(golemMob)).thenReturn(null);
        for (LivingEntity box : List.of(hitbox, otherHitbox)) {
            when(bukkit.getMythicMobInstance(box)).thenReturn(mob);
            when(handler.castHitbox(box)).thenReturn(mock(HitboxEntity.class));
        }
    }

    @AfterEach
    void close() {
        mythic.close();
        modelEngine.close();
    }

    private static DamageEvent damage(LivingEntity damagee) {
        final DamageEvent event = mock(DamageEvent.class);
        when(event.getDamagee()).thenReturn(damagee);
        return event;
    }

    @Test
    @DisplayName("damage to a Golem mob counts, and damage to a ModelEngine hitbox itself doesn't")
    void damage() {
        final DamageEvent golem = damage(golemMob);
        final DamageEvent box = damage(hitbox);

        adapter.onDamageHitboxEntity(golem);
        adapter.onDamageHitboxEntity(box);

        verify(golem, never()).setCancelled(anyBoolean());
        verify(box).setCancelled(true);
    }

    @Test
    @DisplayName("a search nearby finds each mob once, however many hitboxes it has")
    void nearby() {
        final List<KeyValue<LivingEntity, EntityProperty>> found = new ArrayList<>(Stream.of(golemMob, hitbox, otherHitbox)
                .map(entity -> new KeyValue<>(entity, EntityProperty.ENEMY)).toList());

        adapter.onFetchEntity(new FetchNearbyEntityEvent<>(mock(LivingEntity.class), mock(Location.class), found, EntityProperty.ENEMY));

        assertEquals(List.of(golemMob, mythicMob), found.stream().map(KeyValue::getKey).toList());
    }
}
