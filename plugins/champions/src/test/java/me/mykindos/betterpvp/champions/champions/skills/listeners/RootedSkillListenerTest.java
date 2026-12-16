package me.mykindos.betterpvp.champions.champions.skills.listeners;

import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.events.PlayerUseSkillEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Rooted players can't use skills tagged {@link SkillTag#MOVEMENT}, and can use the rest. */
@DisplayName("Rooted players")
class RootedSkillListenerTest {

    private final EffectManager effects = mock(EffectManager.class);
    private final Player player = mock(Player.class);
    private final RootedSkillListener listener = new RootedSkillListener(effects);

    private IChampionsSkill skill(boolean movement) {
        final IChampionsSkill skill = mock(IChampionsSkill.class);
        when(skill.hasSkillTag(SkillTag.MOVEMENT)).thenReturn(movement);
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        when(skill.getDisplayName()).thenReturn(Component.text("Blink"));
        return skill;
    }

    @Test
    @DisplayName("can't use a movement skill")
    void movementSkillIsDenied() {
        when(effects.hasEffect(player, EffectTypes.ROOTED)).thenReturn(true);
        final PlayerUseSkillEvent use = new PlayerUseSkillEvent(player, skill(true), 1);

        listener.onUseMovementSkillWhileRooted(use);

        assertTrue(use.isCancelled());
    }

    @Test
    @DisplayName("can still use other skills")
    void otherSkillIsAllowed() {
        when(effects.hasEffect(player, EffectTypes.ROOTED)).thenReturn(true);
        final PlayerUseSkillEvent use = new PlayerUseSkillEvent(player, skill(false), 1);

        listener.onUseMovementSkillWhileRooted(use);

        assertFalse(use.isCancelled());
    }
}
