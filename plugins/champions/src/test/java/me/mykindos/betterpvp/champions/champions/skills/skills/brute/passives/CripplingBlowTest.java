package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Crippling Blow: the brute's melee axe hits slow the target and don't knock it back. Swords and arrows don't.
 */
@DisplayName("Crippling Blow")
class CripplingBlowTest {

    private final ChampionsManager manager = mock(ChampionsManager.class);
    private final EffectManager effects = mock(EffectManager.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private PlayerMock brute;
    private PlayerMock target;
    private CripplingBlow skill;
    private CripplingBlowInteraction blow;
    private int blowLevel;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The slowness effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        when(manager.getEffects()).thenReturn(effects);
        brute = server.addPlayer();
        target = server.addPlayer();
        skill = skill();
        blow = blow(2);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("slows for 2 seconds at level 1 and half a second more each level")
    void defaultNumbers() {
        assertEquals(2.0, skill.getDuration(1));
        assertEquals(2.5, skill.getDuration(2));
    }

    @Test
    @DisplayName("an axe hit gives the target Slowness I for the level's duration and takes away the knockback")
    void axeHitsCripple() {
        hold("standard_axe");

        final DamageEvent hit = hit(EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        deal(blow, hit);

        verify(effects).addEffect(eq(target), eq(brute), any(), eq(1), eq(2500L));
        assertFalse(hit.isKnockback());
    }

    @Test
    @DisplayName("a sword hit, an arrow, or a brute without the skill cripples nothing")
    void onlyAxeMelee() {
        hold("standard_sword");
        final DamageEvent sword = hit(EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        deal(blow, sword);

        hold("standard_axe");
        final DamageEvent arrow = hit(EntityDamageEvent.DamageCause.PROJECTILE);
        deal(blow, arrow);

        blow = blow(0);
        deal(blow, hit(EntityDamageEvent.DamageCause.ENTITY_ATTACK));

        verify(effects, never()).addEffect(any(), any(Player.class), any(), anyInt(), anyLong());
        assertTrue(sword.isKnockback());
        assertTrue(arrow.isKnockback());
    }

    private CripplingBlow skill() {
        final Champions champions = mock(Champions.class);
        when(champions.getConfig("skills/skills")).thenReturn(new ExtendedYamlConfiguration());
        final CripplingBlow skill = new CripplingBlow(champions, manager);
        skill.loadConfig();
        return skill;
    }

    private CripplingBlowInteraction blow(int level) {
        blowLevel = level;
        return new CripplingBlowInteraction(skill, InteractionRuns.levels(level), mock(SkillCosts.class), effects);
    }

    /** The brute's hit reaches the skill only if they have it, as core's damage input does. */
    private void deal(CripplingBlowInteraction interaction, DamageEvent hit) {
        if (blowLevel > 0) {
            interaction.cripple(brute, blowLevel, hit);
        }
    }

    private void hold(String weapon) {
        final ItemStack item = new ItemStack(Material.IRON_AXE);
        item.editPersistentDataContainer(pdc -> pdc.set(CoreNamespaceKeys.CUSTOM_ITEM_KEY,
                PersistentDataType.STRING, "core:" + weapon));
        brute.getInventory().setItemInMainHand(item);
    }

    private DamageEvent hit(EntityDamageEvent.DamageCause cause) {
        return new DamageEvent(target, brute, null, new VanillaDamageCause(cause), 4.0, "Melee");
    }
}
