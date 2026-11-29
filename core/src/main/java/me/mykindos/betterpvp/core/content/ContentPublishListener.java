package me.mykindos.betterpvp.core.content;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.release.LastMarker;
import me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry;
import me.mykindos.betterpvp.core.item.purity.distribution.PurityDistributionRegistry;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.quest.QuestRegistry;
import me.mykindos.betterpvp.core.quest.conversation.ConversationRegistry;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.network.protocol.ReleaseMessages;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Hot-reloads what the admin console publishes, no restart needed. {@link ReleaseMessages#CONTENT} reloads loot,
 * quests and conversations, and {@link ReleaseMessages#TUNING} reloads purity, reforge bias and rune slot tuning.
 * Both are read again from Postgres, which the notices only point at.
 */
@Singleton
@BPvPListener
public class ContentPublishListener implements Listener {

    private final Core core;
    private final MessageBus bus;
    private final LootTableRegistry lootTableRegistry;
    private final QuestRegistry questRegistry;
    private final ConversationRegistry conversationRegistry;
    private final PurityDistributionRegistry purityDistributionRegistry;
    private final PurityReforgeBiasRegistry purityReforgeBiasRegistry;
    private final RuneSlotDistributionRegistry runeSlotDistributionRegistry;
    private final LastMarker content = new LastMarker();
    private final LastMarker tuning = new LastMarker();

    @Inject
    public ContentPublishListener(Core core, MessageBus bus, LootTableRegistry lootTableRegistry,
                                  QuestRegistry questRegistry, ConversationRegistry conversationRegistry,
                                  PurityDistributionRegistry purityDistributionRegistry,
                                  PurityReforgeBiasRegistry purityReforgeBiasRegistry,
                                  RuneSlotDistributionRegistry runeSlotDistributionRegistry) {
        this.core = core;
        this.bus = bus;
        this.lootTableRegistry = lootTableRegistry;
        this.questRegistry = questRegistry;
        this.conversationRegistry = conversationRegistry;
        this.purityDistributionRegistry = purityDistributionRegistry;
        this.purityReforgeBiasRegistry = purityReforgeBiasRegistry;
        this.runeSlotDistributionRegistry = runeSlotDistributionRegistry;
    }

    @EventHandler
    public void onServerStart(ServerStartEvent event) {
        bus.subscribe(ReleaseMessages.CONTENT, notice -> {
            if (content.moved(notice)) {
                onContentPublished();
            }
        });
        bus.subscribe(ReleaseMessages.TUNING, notice -> {
            if (tuning.moved(notice)) {
                onTuningChanged();
            }
        });
    }

    private void onContentPublished() {
        // Reload on the main thread (loot reload touches Bukkit).
        UtilServer.runTask(core, () -> {
            lootTableRegistry.reload();
            questRegistry.reload();
            conversationRegistry.reload();
        });
    }

    private void onTuningChanged() {
        UtilServer.runTask(core, () -> {
            purityDistributionRegistry.reload();
            purityReforgeBiasRegistry.reload();
            runeSlotDistributionRegistry.reload();
        });
    }
}
