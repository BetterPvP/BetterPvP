package me.mykindos.betterpvp.core.scene.behavior;

import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.bone.ModelBone;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.scene.SceneEntity;
import me.mykindos.betterpvp.core.scene.effect.SceneEffect;
import me.mykindos.betterpvp.core.scene.effect.SceneEffectRegistry;
import me.mykindos.betterpvp.core.scene.effect.ScriptSpec;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Script keyframes on a model play their effect at the body or at the bones they name")
class ScriptEffectBehaviorTest {

    private final List<Location> played = new ArrayList<>();
    private final World world = mock(World.class);
    private final Entity entity = mock(Entity.class);
    private final ActiveModel model = mock(ActiveModel.class, RETURNS_DEEP_STUBS);
    private final ModelEngineScriptDispatcher dispatcher = mock(ModelEngineScriptDispatcher.class);
    private MockedStatic<JavaPlugin> plugins;
    private ScriptEffectBehavior behavior;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        plugins = mockStatic(JavaPlugin.class);
        // An unenabled plugin makes the effect run straight away instead of on the next tick.
        final Core core = mock(Core.class);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        // "mark" records where it played, and a sound without its key can't be read.
        final SceneEffect mark = played::add;
        final SceneEffectRegistry registry = mock(SceneEffectRegistry.class);
        when(registry.knows(anyString())).thenAnswer(invocation ->
                List.of("mark", "sound").contains(invocation.<String>getArgument(0)));
        when(registry.create(any(ScriptSpec.class))).thenAnswer(invocation ->
                invocation.<ScriptSpec>getArgument(0).kind().equals("mark") ? mark : null);
        final SceneEntity owner = mock(SceneEntity.class);
        when(owner.getEntity()).thenReturn(entity);
        when(entity.isValid()).thenReturn(true);
        when(entity.getLocation()).thenAnswer(invocation -> new Location(world, 0, 64, 0, 0f, 0f));
        final Map<String, ModelBone> bones = new LinkedHashMap<>();
        bones.put("hand_left", bone(1));
        bones.put("hand_right", bone(2));
        bones.put("head", bone(3));
        when(model.getBones()).thenReturn(bones);
        when(model.getBone(anyString())).thenAnswer(invocation -> Optional.ofNullable(bones.get(invocation.<String>getArgument(0))));
        when(model.getBlueprint().getName()).thenReturn("test_model");
        behavior = new ScriptEffects(core, () -> dispatcher, registry).on(owner, model);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("with no bone the effect plays at the body, moved by the offset and the forward distance")
    void playsAtTheBody() {
        behavior.onScript(null, "mark;at=0,1,0;fwd=2");

        assertEquals(1, played.size());
        assertEquals(65, played.getFirst().getY(), 1e-9);
        assertEquals(2, played.getFirst().getZ(), 1e-9);
    }

    @Test
    @DisplayName("a bone prefix plays at every matching bone, and missing bones are skipped")
    void playsAtEachBone() {
        behavior.onScript(null, "mark;b=hand*,tail,head");

        assertEquals(List.of(1.0, 2.0, 3.0), played.stream().map(Location::getX).toList());
    }

    @Test
    @DisplayName("unknown kinds, unreadable effects and an unloaded body play nothing")
    void othersPlayNothing() {
        behavior.onScript(null, "thunder;loud");
        behavior.onScript(null, "sound;v=1");
        behavior.onScript(null, "");
        when(entity.isValid()).thenReturn(false);
        behavior.onScript(null, "mark");

        assertTrue(played.isEmpty());
    }

    @Test
    @DisplayName("each keyframe is read once, a prefix matching no bone plays at the body, and start and stop hook the dispatcher")
    void keyframesAreReadOnce() {
        behavior.onScript(null, "mark;b=nothing*");
        behavior.onScript(null, "mark");
        behavior.onScript(null, "mark");
        behavior.start();
        behavior.stop();
        behavior.tick();

        // The prefix matches no bone, which leaves the keyframe with no bones, so it plays at the body like the others.
        assertEquals(3, played.size());
        verify(dispatcher).register(behavior);
        verify(dispatcher).unregister(behavior);
        verify(model, times(1)).getBones();
    }

    private ModelBone bone(double x) {
        final ModelBone bone = mock(ModelBone.class);
        when(bone.getLocation()).thenReturn(new Location(world, x, 70, 0));
        return bone;
    }
}
