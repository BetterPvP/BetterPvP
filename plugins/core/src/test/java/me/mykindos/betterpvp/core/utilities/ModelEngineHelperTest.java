package me.mykindos.betterpvp.core.utilities;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.animation.BlueprintAnimation;
import com.ticxo.modelengine.api.animation.handler.IPriorityHandler;
import com.ticxo.modelengine.api.generator.blueprint.ModelBlueprint;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.utils.MiscUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ModelEngineHelperTest {

    private final MockedStatic<ModelEngineAPI> api = Mockito.mockStatic(ModelEngineAPI.class);
    private final ActiveModel model = mock(ActiveModel.class);
    private final IPriorityHandler handler = mock(IPriorityHandler.class);
    private final ModelBlueprint market = mock(ModelBlueprint.class);
    private final ModelBlueprint blacksmith = mock(ModelBlueprint.class);

    @BeforeEach
    void setUp() {
        when(model.getAnimationHandler()).thenReturn(handler);
        when(model.getBlueprint()).thenReturn(market);
        when(market.getAnimations()).thenReturn(Map.of("stand", mock(BlueprintAnimation.class)));
        when(blacksmith.getAnimations()).thenReturn(Map.of("hammer", mock(BlueprintAnimation.class)));
        when(blacksmith.getName()).thenReturn("blacksmith");
        api.when(() -> ModelEngineAPI.getBlueprint("blacksmith")).thenReturn(blacksmith);
    }

    @AfterEach
    void close() {
        api.close();
    }

    @Test
    void aModelHasItsOwnClipsAndThoseOfAnotherInstalledModel() {
        assertTrue(ModelEngineHelper.hasAnimation(model, "stand"));
        assertFalse(ModelEngineHelper.hasAnimation(model, "hammer"));
        assertTrue(ModelEngineHelper.hasAnimation(model, "blacksmith:hammer"));
        assertFalse(ModelEngineHelper.hasAnimation(model, "blacksmith:stand"));
        assertFalse(ModelEngineHelper.hasAnimation(model, "missing:hammer"));
    }

    @Test
    void anotherModelsClipIsPlayedAndStoppedFromThatModel() {
        ModelEngineHelper.playAnimation(model, "blacksmith:hammer", 0.2, 0.2, 1, false);
        verify(handler).playAnimation(blacksmith, "hammer", 0.2, 0.2, 1, false);

        ModelEngineHelper.stopAnimation(model, "blacksmith:hammer", 0.2);
        verify(handler).stopAnimation(MiscUtils.createAnimationRef("blacksmith", "hammer"));
    }
}
