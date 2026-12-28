package me.mykindos.betterpvp.core.world.settler.presence;

import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import me.mykindos.betterpvp.core.utilities.events.GetEntityRelationshipEvent;
import me.mykindos.betterpvp.core.world.settler.Settler;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SettlerRelationsTest {

    private final SettlerFixture settlers = new SettlerFixture();
    private final SettlerRelations relations = new SettlerRelations(settlers.fixture.registry);
    private final Player player = settlers.fixture.player(settlers.fixture.position());

    @AfterEach
    void close() {
        settlers.close();
    }

    private LivingEntity settler() {
        final Settler settler = settlers.idle();
        settlers.install();
        return settlers.materialize(settler);
    }

    private static LivingEntity stranger() {
        final LivingEntity stranger = mock(LivingEntity.class);
        when(stranger.getUniqueId()).thenReturn(UUID.randomUUID());
        return stranger;
    }

    private EntityProperty relation(LivingEntity entity, LivingEntity target) {
        final GetEntityRelationshipEvent event = new GetEntityRelationshipEvent(entity, target);
        event.setEntityProperty(EntityProperty.ENEMY);
        relations.onRelationship(event);
        return event.getEntityProperty();
    }

    @Test
    void aSettlerAndAPlayerAreFriendsBothWays() {
        final LivingEntity settler = settler();

        assertEquals(EntityProperty.FRIENDLY, relation(player, settler));
        assertEquals(EntityProperty.FRIENDLY, relation(settler, player));
        assertEquals(EntityProperty.ENEMY, relation(player, stranger()));
    }

    @Test
    void anAbilityFindsSettlersAsFriendsAndLeavesOthersAsTheyWere() {
        final KeyValue<LivingEntity, EntityProperty> settler = new KeyValue<>(settler(), EntityProperty.ENEMY);
        final KeyValue<LivingEntity, EntityProperty> stranger = new KeyValue<>(stranger(), EntityProperty.ENEMY);

        relations.onFetchNearby(new FetchNearbyEntityEvent<>(player, settlers.fixture.position(),
                List.of(settler, stranger), EntityProperty.ENEMY));

        assertEquals(EntityProperty.FRIENDLY, settler.getValue());
        assertEquals(EntityProperty.ENEMY, stranger.getValue());
    }
}
