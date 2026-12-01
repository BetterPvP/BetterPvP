package me.mykindos.betterpvp.core.effects;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.effects.listeners.EffectListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.AntiHealListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.EntangledListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.FrenzyListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.FrozenListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.ImmuneListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.InvulnerableListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.NoFallListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.NoJumpListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.NoSprintListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.PinListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.PoisonListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.ProtectionListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.ResistanceListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.RootedListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.StrengthListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.StunListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.VanishListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.VulnerabilityListener;
import me.mykindos.betterpvp.core.effects.listeners.effects.WeaknessListener;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * What each effect does while a player or mob has it, and clearing effects when they end, die or log out.
 */
public final class EffectsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    EffectsFeature(AntiHealListener antiHealListener,
            EffectListener effectListener,
            EntangledListener entangledListener,
            FrenzyListener frenzyListener,
            FrozenListener frozenListener,
            ImmuneListener immuneListener,
            InvulnerableListener invulnerableListener,
            NoFallListener noFallListener,
            NoJumpListener noJumpListener,
            NoSprintListener noSprintListener,
            PinListener pinListener,
            PoisonListener poisonListener,
            ProtectionListener protectionListener,
            ResistanceListener resistanceListener,
            RootedListener rootedListener,
            StrengthListener strengthListener,
            StunListener stunListener,
            VanishListener vanishListener,
            VulnerabilityListener vulnerabilityListener,
            WeaknessListener weaknessListener) {
        this.listeners = List.of(antiHealListener, effectListener, entangledListener, frenzyListener, frozenListener,
                immuneListener, invulnerableListener, noFallListener, noJumpListener, noSprintListener, pinListener,
                poisonListener, protectionListener, resistanceListener, rootedListener, strengthListener, stunListener,
                vanishListener, vulnerabilityListener, weaknessListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
