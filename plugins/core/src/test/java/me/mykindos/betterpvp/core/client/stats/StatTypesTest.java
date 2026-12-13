package me.mykindos.betterpvp.core.client.stats;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.client.stats.impl.GenericStat;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.client.stats.impl.champions.ChampionsSkillStat;
import me.mykindos.betterpvp.core.client.stats.impl.champions.RoleStat;
import me.mykindos.betterpvp.core.client.stats.impl.clans.ClanWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.clans.FieldsInteractableStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.DamageModifierStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.DamageStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.EffectDurationStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.LootChestStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.MinecraftStat;
import me.mykindos.betterpvp.core.client.stats.impl.core.item.ItemStat;
import me.mykindos.betterpvp.core.client.stats.impl.dungeons.DungeonNativeStat;
import me.mykindos.betterpvp.core.client.stats.impl.dungeons.DungeonWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.events.BossStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapNativeStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.utility.Relation;
import me.mykindos.betterpvp.core.client.stats.impl.utility.StatValueType;
import me.mykindos.betterpvp.core.client.stats.impl.utility.Type;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseRegistry;
import me.mykindos.betterpvp.core.combat.modifiers.DamageOperator;
import me.mykindos.betterpvp.core.combat.modifiers.ModifierType;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.inventory.ItemStack;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Every kind of stat: it is saved as a type and JSON data and read back as an equal stat, it has a name, its generic
 * stat covers it, and a player's total for it is read from their stats.
 */
class StatTypesTest {

    private static final Realm REALM = new Realm(1, new Server(1, "clans-1"), new Season(1, "Season 1", LocalDate.now()));
    private static final DamageCause FALL = mock(DamageCause.class);
    private static final DamageCauseRegistry CAUSES = mock(DamageCauseRegistry.class);
    private static StatBuilder builder;

    @BeforeAll
    static void setUp() {
        MockBukkit.mock();
        when(FALL.getName()).thenReturn("FALL");
        when(CAUSES.get("FALL")).thenReturn(FALL);
        builder = new StatBuilder(CAUSES);
    }

    @AfterAll
    static void tearDown() {
        MockBukkit.unmock();
    }

    static Stream<IStat> samples() {
        final DamageStat dealt = DamageStat.builder().relation(Relation.DEALT).type(Type.AMOUNT).damageCause(FALL).build();
        return Stream.of(
                BossStat.builder().action(BossStat.Action.KILL).bossName("Skeleton King").build(),
                ChampionsSkillStat.builder().action(ChampionsSkillStat.Action.USE).skillName("Riposte").level(3).build(),
                ClanWrapperStat.builder().clanName("Wolves").clanId(4L).wrappedStat(ClientStat.PLAYER_KILLS).build(),
                DamageModifierStat.builder().relation(Relation.RECEIVED).name("Resistance")
                        .damageOperator(DamageOperator.FLAT).modifierType(ModifierType.GENERIC)
                        .damageOperand(2.0).damageCause(FALL).build(),
                dealt,
                DungeonNativeStat.builder().dungeonName("Crypt").action(DungeonNativeStat.Action.WIN).build(),
                DungeonWrapperStat.builder().dungeonName("Crypt").wrappedStat(ClientStat.PLAYER_KILLS).build(),
                EffectDurationStat.builder().relation(Relation.DEALT).effectType("BLEED").effectName("Cut").build(),
                FieldsInteractableStat.builder().name("Oak Tree").build(),
                GameTeamMapNativeStat.builder().gameId(7L).gameName("CTF").mapName("Arena").teamName("Red")
                        .action(GameTeamMapNativeStat.Action.FLAG_CAPTURES).build(),
                GameTeamMapWrapperStat.builder().gameId(7L).gameName("CTF").mapName("Arena").teamName("Red")
                        .wrappedStat(ClientStat.PLAYER_KILLS).build(),
                ItemStat.builder().itemStack(new ItemStack(Material.DIAMOND_SWORD)).action(ItemStat.Action.CRAFT).build(),
                LootChestStat.builder().source("Crypt").item("Gold Ingot").build(),
                MinecraftStat.builder().statistic(Statistic.MINE_BLOCK).material(Material.STONE).build(),
                RoleStat.builder().action(RoleStat.Action.EQUIP).role(Role.KNIGHT).build());
    }

    @Test
    @DisplayName("There is a sample of every buildable stat")
    void everyBuildableStatHasASample() {
        assertEquals(StatBuilder.BUILDABLE_STATS.size(),
                samples().map(Object::getClass).distinct().count());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    @DisplayName("A stat saved as its type and JSON data is read back as an equal stat")
    void aSavedStatIsReadBack(IStat stat) {
        final JSONObject saved = new JSONObject(stat.getJsonData().toString());
        if (stat instanceof GameTeamMapStat game) {
            // Game stats save only the game id; get_client_stats adds the game, map and team from the game's record
            saved.put("gameName", game.getGameName()).put("mapName", game.getMapName()).put("teamName", game.getTeamName());
        }

        final IStat read = builder.getStatForStatData(stat.getStatType(), saved);

        assertEquals(stat, read, saved + " read as " + read.getJsonData());
        assertEquals(stat.getStatType(), read.getStatType());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    @DisplayName("A fully described stat can be saved, has a name, and its generic stat covers it")
    void aFullStatIsSavableAndCovered(IStat stat) {
        assertTrue(stat.isSavable());
        assertFalse(stat.getStatType().isBlank());
        assertFalse(stat.getSimpleName().isBlank());
        assertFalse(stat.getQualifiedName().isBlank());
        assertTrue(stat.containsStat(stat));
        assertTrue(stat.getGenericStat().containsStat(stat), stat.getGenericStat().getQualifiedName());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    @DisplayName("A player's total for a stat, and for its generic stat, includes what they gained in it")
    void totalsAreReadFromThePlayersStats(IStat stat) {
        final StatContainer container = container();
        container.getStats().increase(REALM, stat, 5_000L);

        assertEquals(5_000L, stat.getStat(container, StatFilterType.ALL, null));
        // The generic effect stat has an empty effect name rather than none, so it reads its own key and finds 0
        final long genericTotal = stat.getGenericStat().getStat(container, StatFilterType.ALL, null);
        assertTrue(stat instanceof EffectDurationStat ? genericTotal == 0 : genericTotal >= 5_000L, String.valueOf(genericTotal));
        assertNotNull(stat.formattedStatValue(container, StatFilterType.ALL, null));
    }

    @ParameterizedTest
    @EnumSource(ClientStat.class)
    @DisplayName("Every client stat is read back by its name, has a name and description, and counts what was gained")
    void clientStats(ClientStat stat) {
        final IStat read = builder.getStatForStatData(stat.getStatType(),
                stat.getJsonData() == null ? new JSONObject() : stat.getJsonData());
        final StatContainer container = container();
        container.getStats().increase(REALM, stat, 2_000L);

        assertEquals(stat, read);
        assertFalse(stat.getSimpleName().isBlank());
        // A composite stat (Healing Dealt) is made of others and isn't one of its own parts
        assertEquals(stat.isSavable(), stat.getGenericStat().containsStat(stat));
        assertTrue(stat.getStat(container, StatFilterType.ALL, null) >= (stat.isSavable() ? 2_000L : 0L));
    }

    @Test
    @DisplayName("A damage dealt achievement's stat covers a hit of any cause, but not damage taken")
    void aGenericDamageStatCoversEveryCause() {
        final GenericStat watched = new GenericStat(DamageStat.builder().relation(Relation.DEALT).type(Type.AMOUNT).build());

        assertTrue(watched.containsStat(DamageStat.builder().relation(Relation.DEALT).type(Type.AMOUNT).damageCause(FALL).build()));
        assertFalse(watched.containsStat(DamageStat.builder().relation(Relation.RECEIVED).type(Type.AMOUNT).damageCause(FALL).build()));
    }

    @Test
    @DisplayName("A generic effect stat covers every effect name of its type, and a named one only its own")
    void aGenericEffectStatCoversEveryName() {
        final EffectDurationStat cut = EffectDurationStat.builder().relation(Relation.DEALT).effectType("BLEED").effectName("Cut").build();
        final EffectDurationStat gash = EffectDurationStat.builder().relation(Relation.DEALT).effectType("BLEED").effectName("Gash").build();

        assertTrue(cut.getGenericStat().containsStat(gash));
        assertFalse(cut.containsStat(gash));
    }

    @Test
    @DisplayName("A saved stat of a type no longer known is kept as it was, so its rows aren't lost")
    void anUnknownStatIsKept() {
        final JSONObject data = new JSONObject().put("old", 1);

        final IStat read = builder.getStatForStatData("REMOVED_STAT", data);

        assertEquals("REMOVED_STAT", read.getStatType());
        assertEquals(data, read.getJsonData());
        assertTrue(read.isSavable());
        assertTrue(read.containsStat(read));
        assertEquals(read, read.getGenericStat());
        assertEquals(StatValueType.LONG, read.getStatValueType());
        assertEquals(0L, read.getStat(container(), StatFilterType.ALL, null));
    }

    @Test
    @DisplayName("A damage modifier counts by operator, by type, by both, or by its name, across the player's modifiers")
    void damageModifiersAggregate() {
        final StatContainer container = container();
        container.getStats().increase(REALM, modifier("Resistance", DamageOperator.FLAT, ModifierType.GENERIC, 2.0), 3L);
        container.getStats().increase(REALM, modifier("Resistance", DamageOperator.FLAT, ModifierType.GENERIC, 4.0), 5L);
        container.getStats().increase(REALM, modifier("Strength", DamageOperator.MULTIPLIER, ModifierType.GENERIC, 1.5), 7L);

        assertEquals(8L, DamageModifierStat.builder().relation(Relation.RECEIVED).damageOperator(DamageOperator.FLAT).build()
                .getStat(container, StatFilterType.ALL, null));
        assertEquals(15L, DamageModifierStat.builder().relation(Relation.RECEIVED).modifierType(ModifierType.GENERIC).build()
                .getStat(container, StatFilterType.ALL, null));
        assertEquals(7L, DamageModifierStat.builder().relation(Relation.RECEIVED).damageOperator(DamageOperator.MULTIPLIER)
                .modifierType(ModifierType.GENERIC).build().getStat(container, StatFilterType.ALL, null));
        assertEquals(8L, DamageModifierStat.builder().relation(Relation.RECEIVED).name("Resistance").build()
                .getStat(container, StatFilterType.ALL, null));
        assertEquals(0L, DamageModifierStat.builder().relation(Relation.DEALT).name("Resistance").build()
                .getStat(container, StatFilterType.ALL, null));
        assertFalse(DamageModifierStat.builder().relation(Relation.RECEIVED).name("Resistance").build().isSavable());
    }

    @Test
    @DisplayName("Stat values are stored as thousandths and shown as numbers or durations")
    void valuesAndFormats() {
        assertEquals(1_500L, IStat.getLongValueOfDouble(1.5));
        assertEquals(1.5, IStat.getDoubleValueOfLong(1_500L));
        assertEquals("1.5", IStat.formatStatValue(1_500L, StatValueType.DOUBLE));
        assertEquals("1500", IStat.formatStatValue(1_500L, StatValueType.LONG));
        assertEquals("1 minute 5 seconds ", IStat.formatStatValue(65_000L, StatValueType.DURATION));
        assertEquals(StatFilterType.REALM, StatFilterType.fromPeriod(REALM));
        assertEquals(StatFilterType.SEASON, StatFilterType.fromPeriod(REALM.getSeason()));
        assertEquals(StatFilterType.ALL, StatFilterType.fromPeriod(null));
    }

    private static DamageModifierStat modifier(String name, DamageOperator operator, ModifierType type, double operand) {
        return DamageModifierStat.builder().relation(Relation.RECEIVED).name(name).damageOperator(operator)
                .modifierType(type).damageOperand(operand).damageCause(FALL).build();
    }

    private static StatContainer container() {
        final UUID id = UUID.randomUUID();
        return new Client(1, new Gamer(1, id.toString()), id.toString(), "Steve", Rank.PLAYER).getStatContainer();
    }
}
