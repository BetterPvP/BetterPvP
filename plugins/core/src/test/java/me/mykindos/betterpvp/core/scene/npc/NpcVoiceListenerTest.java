package me.mykindos.betterpvp.core.scene.npc;

import dev.brauw.golem.api.ShownModel;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.SceneObjectInteractEvent;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("NPC voices")
class NpcVoiceListenerTest {

    /** The longest an NPC stays quiet. */
    private static final int LONGEST_PAUSE = 30 * 20;

    private final SceneObjectRegistry registry = mock(SceneObjectRegistry.class);
    private final SoundManager soundManager = mock(SoundManager.class);
    private final SceneObjectFactory factory = mock(SceneObjectFactory.class);
    private final NpcVoiceListener voices = new NpcVoiceListener(registry, soundManager);
    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        final Models models = mock(Models.class);
        when(factory.getModels()).thenReturn(models);
        when(models.wear(any(), anyString())).thenReturn(mock(ShownModel.class));
        when(models.wear(any(), anyString(), anyString())).thenReturn(mock(ShownModel.class));
        when(soundManager.hears(player, SoundCategory.AMBIENT)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("follow the skin, a skin nobody listed is a townsman, and a model that isn't a person says nothing")
    void followTheSkin() {
        final ModeledNPC npc = npc(0);

        npc.wear("scene_market_1", "skin_resident_7");
        assertEquals(NpcVoice.WOMAN, npc.getVoice());
        npc.wear("scene_market_1", "skin_from_later");
        assertEquals(NpcVoice.TOWNSMAN, npc.getVoice());
        npc.wear("npc_librarian");
        assertEquals(NpcVoice.OLD_MAN, npc.getVoice());
        npc.wear("portal");
        assertNull(npc.getVoice());
        npc.speakAs("skin_blacksmith");
        assertEquals(NpcVoice.GRUFF, npc.getVoice());
    }

    @Test
    @DisplayName("answer a click at the NPC, once a second at most while the button is held")
    void answerAClick() {
        final ModeledNPC npc = npc(3);
        npc.speakAs("skin_resident_2");

        voices.onInteract(new SceneObjectInteractEvent(player, npc));
        voices.onInteract(new SceneObjectInteractEvent(player, npc));
        assertEquals(1, player.getHeardSounds().size());
        assertTrue(player.getHeardSounds().getFirst().getSound().startsWith("betterpvp:npc.click.old_woman."));
        assertEquals(npc.getEntity().getLocation().getBlockX(), player.getHeardSounds().getFirst().getLocation().getBlockX());

        server.getScheduler().performTicks(20);
        voices.onInteract(new SceneObjectInteractEvent(player, npc));
        assertEquals(2, player.getHeardSounds().size());
    }

    @Test
    @DisplayName("say nothing when the clicked NPC has none")
    void silentNpc() {
        voices.onInteract(new SceneObjectInteractEvent(player, npc(0)));

        assertTrue(player.getHeardSounds().isEmpty());
    }

    @Test
    @DisplayName("speak in the background after a pause, one NPC at a time however many stand near")
    void speakInBackground() {
        stand(speaking(2), speaking(4), speaking(6));

        voices.speakInBackground();
        assertTrue(player.getHeardSounds().isEmpty());

        server.getScheduler().performTicks(LONGEST_PAUSE);
        voices.speakInBackground();
        voices.speakInBackground();

        assertEquals(1, player.getHeardSounds().size());
        assertTrue(player.getHeardSounds().getFirst().getSound().startsWith("betterpvp:npc.background.lifting."));
    }

    @Test
    @DisplayName("stay quiet far away, and for a player who switched ambient sounds off")
    void stayQuiet() {
        stand(speaking(11));
        voices.speakInBackground();
        server.getScheduler().performTicks(LONGEST_PAUSE);
        voices.speakInBackground();

        stand(speaking(2));
        when(soundManager.hears(player, SoundCategory.AMBIENT)).thenReturn(false);
        server.getScheduler().performTicks(LONGEST_PAUSE);
        voices.speakInBackground();

        assertTrue(player.getHeardSounds().isEmpty());
    }

    private void stand(ModeledNPC... npcs) {
        when(registry.getObjects(ModeledNPC.class)).thenReturn(List.of(npcs));
    }

    private ModeledNPC speaking(int blocksAway) {
        final ModeledNPC npc = npc(blocksAway);
        npc.speakAs("skin_lumberjack");
        return npc;
    }

    private ModeledNPC npc(int blocksAway) {
        final Location location = player.getLocation().add(blocksAway, 0, 0);
        final ModeledNPC npc = new ModeledNPC(factory);
        npc.init(player.getWorld().spawnEntity(location, EntityType.ZOMBIE));
        return npc;
    }
}
