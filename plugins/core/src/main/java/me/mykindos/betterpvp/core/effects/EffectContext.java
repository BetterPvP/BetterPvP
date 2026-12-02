package me.mykindos.betterpvp.core.effects;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;

/**
 * The services effect types use in their hooks. Each effect type is a single constant in {@link EffectTypes}, built
 * before anything can be injected, so whoever calls a hook hands these in with the call.
 */
@Singleton
public final class EffectContext {

    private final ClientManager clientManager;
    private final Core core;
    private final DamageEventProcessor damageEventProcessor;
    private final DamageLogManager damageLogManager;
    private final EffectManager effectManager;
    private final EntityHealthService entityHealthService;

    @Inject
    EffectContext(ClientManager clientManager, Core core, DamageEventProcessor damageEventProcessor,
                  DamageLogManager damageLogManager, EffectManager effectManager,
                  EntityHealthService entityHealthService) {
        this.clientManager = clientManager;
        this.core = core;
        this.damageEventProcessor = damageEventProcessor;
        this.damageLogManager = damageLogManager;
        this.effectManager = effectManager;
        this.entityHealthService = entityHealthService;
    }

    public ClientManager clientManager() {
        return clientManager;
    }

    /** The plugin effects schedule tasks, hide entities and keep metadata under. */
    public Core core() {
        return core;
    }

    public DamageEventProcessor damageEventProcessor() {
        return damageEventProcessor;
    }

    public DamageLogManager damageLogManager() {
        return damageLogManager;
    }

    public EffectManager effectManager() {
        return effectManager;
    }

    public EntityHealthService entityHealthService() {
        return entityHealthService;
    }
}
