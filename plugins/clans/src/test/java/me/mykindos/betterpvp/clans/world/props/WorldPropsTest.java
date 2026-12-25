package me.mykindos.betterpvp.clans.world.props;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import dev.brauw.mapper.region.PerspectiveRegion;
import dev.brauw.mapper.region.RegionOptions;
import java.util.List;
import java.util.Set;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;
import me.mykindos.betterpvp.core.scene.behavior.ScriptEffectBehavior;
import me.mykindos.betterpvp.core.scene.behavior.ScriptEffects;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.utilities.ModelEngineHelper;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.mapper.RegionIndex;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.MockedStatic;

@DisplayName("Props in a world")
class WorldPropsTest {

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("have the size that their datapoint says")
    void size() {
        final World world = MockBukkit.mock().addSimpleWorld("world");
        final Location at = new Location(world, 0.5, 64, 0.5);
        final PerspectiveRegion marker = new PerspectiveRegion("prop", at, RegionOptions.builder().tags(Set.of("model:barrel", "size:2.5")).build());
        final ScriptEffects effects = mock(ScriptEffects.class);
        when(effects.on(any(), any())).thenReturn(mock(ScriptEffectBehavior.class));
        final WorldProps props = new WorldProps(mock(ClansSceneObjectFactory.class), mock(SceneInteractionRegistry.class),
                mock(PropArchetypeRegistry.class), mock(WorldContentService.class), mock(Clans.class), effects);
        final ActiveModel barrel = mock(ActiveModel.class);
        try (MockedStatic<ModelEngineAPI> modelEngine = mockStatic(ModelEngineAPI.class);
             MockedStatic<ModelEngineHelper> helper = mockStatic(ModelEngineHelper.class)) {
            modelEngine.when(() -> ModelEngineAPI.createActiveModel("barrel")).thenReturn(barrel);
            modelEngine.when(() -> ModelEngineAPI.getModeledEntity(any(Entity.class))).thenReturn(mock(ModeledEntity.class));
            props.sceneObjects(world, RegionIndex.of(world, List.of(marker))).getFirst().getObject().init(world.spawn(at, ItemDisplay.class));
        }
        verify(barrel).setScale(2.5);
    }
}
