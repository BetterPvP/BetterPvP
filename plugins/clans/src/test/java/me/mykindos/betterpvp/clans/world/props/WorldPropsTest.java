package me.mykindos.betterpvp.clans.world.props;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.brauw.golem.api.ShownModel;
import java.util.List;
import java.util.Set;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.scene.behavior.ScriptEffectBehavior;
import me.mykindos.betterpvp.core.scene.behavior.ScriptEffects;
import me.mykindos.betterpvp.core.scene.interaction.SceneInteractionRegistry;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.RegionOptions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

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
        final Models models = mock(Models.class);
        final ShownModel barrel = mock(ShownModel.class);
        when(models.wear(any(), eq("barrel"))).thenReturn(barrel);
        final ClansSceneObjectFactory factory = mock(ClansSceneObjectFactory.class);
        when(factory.getModels()).thenReturn(models);
        final WorldProps props = new WorldProps(factory, mock(SceneInteractionRegistry.class),
                mock(PropArchetypeRegistry.class), mock(WorldContentService.class), mock(Clans.class), effects);
        props.sceneObjects(world, RegionIndex.of(world, List.of(marker))).getFirst().getObject().init(world.spawn(at, ItemDisplay.class));
        verify(barrel).setSize(2.5f);
    }

    @Test
    @DisplayName("wait for the models, which load after the first worlds")
    void waitForModels() {
        final WorldContentService service = mock(WorldContentService.class);
        new WorldProps(mock(ClansSceneObjectFactory.class), mock(SceneInteractionRegistry.class),
                mock(PropArchetypeRegistry.class), service, mock(Clans.class), mock(ScriptEffects.class)).register();
        verify(service).register(any(), argThat(WorldContentBinding::isRequiresModels));
    }
}
