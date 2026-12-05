package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.FleshHook;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlast;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("A skill augment")
class SkillAugmentTest {

    private static final SkillAugment SWIFTNESS = SkillAugment.builder(AugmentId.of("swiftness"), "Swiftness",
            AugmentKind.STAT, ItemRarity.COMMON, 4)
            .target(AugmentTarget.ANY)
            .value(AugmentValueKeys.COOLDOWN_REDUCTION, 0.08, 0.12, 0.16, 0.20)
            .rerollWeight(80)
            .build();

    @Test
    @DisplayName("moves up one rarity step for each tier above I")
    void tierRarity() {
        assertEquals(ItemRarity.COMMON, SWIFTNESS.rarity(1));
        assertEquals(ItemRarity.UNCOMMON, SWIFTNESS.rarity(2));
        assertEquals(ItemRarity.RARE, SWIFTNESS.rarity(3));
        assertEquals(ItemRarity.EPIC, SWIFTNESS.rarity(4));
        assertThrows(IllegalArgumentException.class, () -> SWIFTNESS.rarity(5));
        assertThrows(IllegalArgumentException.class, () -> SWIFTNESS.rarity(0));
    }

    @Test
    @DisplayName("never reaches past Legendary")
    void neverMythical() {
        assertThrows(IllegalArgumentException.class, () -> SkillAugment.builder(AugmentId.of("too-rare"), "Too Rare",
                AugmentKind.STAT, ItemRarity.EPIC, 3).build());
        assertEquals(ItemRarity.LEGENDARY, SkillAugment.builder(AugmentId.of("just-right"), "Just Right",
                AugmentKind.STAT, ItemRarity.EPIC, 2).build().rarity(2));
    }

    @Test
    @DisplayName("is Mythical only as a single tier based there")
    void singleTierMythical() {
        assertEquals(ItemRarity.MYTHICAL, SkillAugment.builder(AugmentId.of("mythic"), "Mythic", AugmentKind.STAT,
                ItemRarity.MYTHICAL, 1).build().rarity(1));
        assertThrows(IllegalArgumentException.class, () -> SkillAugment.builder(AugmentId.of("climbs"), "Climbs",
                AugmentKind.STAT, ItemRarity.LEGENDARY, 2).build());
    }

    @Test
    @DisplayName("is socketed under one key per tier, and its crystals under another")
    void keys() {
        final SkillAugment mastery = SkillAugment.builder(AugmentId.of("sword-mastery"), "Sword Mastery",
                AugmentKind.LEVEL, ItemRarity.UNCOMMON, 2).target(AugmentTarget.SWORD).build();
        assertEquals("champions:sword_mastery_2", mastery.socketableKey(2).toString());
        assertEquals("champions:sword_mastery_2_crystal", mastery.crystalKey(2).toString());
        assertEquals("champions:swiftness_1", SWIFTNESS.socketableKey(1).toString());
    }

    @Test
    @DisplayName("rejects an id that is not kebab case")
    void kebabId() {
        assertThrows(IllegalArgumentException.class, () -> AugmentId.of("Sword_Mastery"));
    }

    @Test
    @DisplayName("needs one default per tier, or one for all of them")
    void defaultsPerTier() {
        assertThrows(IllegalArgumentException.class, () -> SkillAugment.builder(AugmentId.of("bad"), "Bad",
                AugmentKind.STAT, ItemRarity.COMMON, 3).value(AugmentValueKey.percent("x"), 0.1, 0.2).build());
        final SkillAugment flat = SkillAugment.builder(AugmentId.of("flat"), "Flat", AugmentKind.STAT,
                ItemRarity.COMMON, 3).value(AugmentValueKey.number("x"), 4).build();
        assertEquals(4, flat.defaultValue(AugmentValueKey.number("x"), 3));
    }

    @Test
    @DisplayName("reads a value only through a key it declares, name and format alike")
    void valuesByKey() {
        final SkillAugment quickdraw = AugmentCatalogue.all().stream()
                .filter(augment -> augment.getAugmentId().equals(RangerAugments.QUICKDRAW))
                .findFirst().orElseThrow();
        final SkillAugmentTier tier = new SkillAugmentTier(quickdraw, 1, mock(AugmentItemTypes.class));

        assertEquals(1, tier.value(AugmentValueKeys.COOLDOWN_SECONDS_PER_HIT));
        assertTrue(quickdraw.hasValue(AugmentValueKeys.COOLDOWN_SECONDS_PER_HIT));
        // Aftershock's value has the same name in config but is a share, so it is another key
        assertFalse(quickdraw.hasValue(AugmentValueKeys.COOLDOWN_SHARE_PER_HIT));
        assertThrows(IllegalArgumentException.class, () -> tier.value(AugmentValueKeys.COOLDOWN_SHARE_PER_HIT));
        assertThrows(IllegalArgumentException.class, () -> tier.value(AugmentValueKeys.DAMAGE));
    }

    @Test
    @DisplayName("goes on weapons and armour as its target says")
    void slots() {
        assertEquals(EnumSet.allOf(AugmentSlot.class), SWIFTNESS.slots());
        assertEquals(Set.of(AugmentSlot.WEAPON), build(AugmentTarget.AXE).slots());
        assertEquals(Set.of(AugmentSlot.WEAPON), build(AugmentTarget.ACTIVE).slots());
        assertEquals(Set.of(AugmentSlot.ARMOR), build(AugmentTarget.PASSIVE).slots());
        assertEquals(Set.of(AugmentSlot.ARMOR), skill(Role.ASSASSIN, Backstab.class, SkillType.PASSIVE_B).slots());
        assertEquals(Set.of(AugmentSlot.WEAPON), skill(Role.MAGE, FireBlast.class, SkillType.AXE).slots());
    }

    @Test
    @DisplayName("is accepted only by weapons of its type")
    void weapons() {
        final SkillAugment axe = build(AugmentTarget.AXE);
        assertTrue(axe.acceptsWeapon(SkillType.AXE));
        assertFalse(axe.acceptsWeapon(SkillType.SWORD));
        assertFalse(axe.acceptsWeapon(null));

        final SkillAugment active = build(AugmentTarget.ACTIVE);
        assertTrue(active.acceptsWeapon(SkillType.SWORD));
        assertTrue(active.acceptsWeapon(SkillType.BOW));
        assertFalse(active.acceptsWeapon(SkillType.PASSIVE_A));

        assertFalse(build(AugmentTarget.PASSIVE).acceptsWeapon(SkillType.SWORD));
        assertTrue(skill(Role.MAGE, FireBlast.class, SkillType.AXE).acceptsWeapon(SkillType.AXE));
        assertFalse(skill(Role.MAGE, FireBlast.class, SkillType.AXE).acceptsWeapon(SkillType.SWORD));
    }

    @Test
    @DisplayName("is accepted by armour for passives, and by its role's armour for one passive")
    void armour() {
        assertTrue(build(AugmentTarget.PASSIVE).acceptsArmor(null));
        assertTrue(SWIFTNESS.acceptsArmor(Role.KNIGHT));
        assertFalse(build(AugmentTarget.SWORD).acceptsArmor(Role.KNIGHT));

        final SkillAugment ambush = skill(Role.ASSASSIN, Backstab.class, SkillType.PASSIVE_B);
        assertTrue(ambush.acceptsArmor(Role.ASSASSIN));
        assertFalse(ambush.acceptsArmor(Role.KNIGHT));
        assertFalse(ambush.acceptsArmor(null));
        assertFalse(skill(Role.MAGE, FireBlast.class, SkillType.AXE).acceptsArmor(Role.MAGE));
    }

    @Test
    @DisplayName("applies to the skills its target and requirement allow")
    void appliesTo() {
        final IChampionsSkill fireBlast = skillMock(FireBlast.class, Role.MAGE, SkillType.AXE, SkillTag.PROJECTILE,
                SkillTag.AREA);
        final IChampionsSkill backstab = skillMock(Backstab.class, Role.ASSASSIN, SkillType.PASSIVE_B, SkillTag.MELEE);
        final IChampionsSkill swordSkill = skillMock(FleshHook.class, Role.BRUTE, SkillType.SWORD, SkillTag.PROJECTILE);
        final IChampionsSkill global = skillMock(IChampionsSkill.class, null, SkillType.GLOBAL);

        assertTrue(SWIFTNESS.appliesTo(fireBlast));
        assertTrue(SWIFTNESS.appliesTo(backstab));
        assertFalse(SWIFTNESS.appliesTo(global));

        final SkillAugment multishot = SkillAugment.builder(AugmentId.of("multishot"), "Multishot",
                AugmentKind.GENERIC_OVERRIDE, ItemRarity.RARE, 3).target(AugmentTarget.ACTIVE)
                .requires(SkillTag.PROJECTILE).build();
        assertTrue(multishot.appliesTo(fireBlast));
        assertTrue(multishot.appliesTo(swordSkill));
        assertFalse(multishot.appliesTo(backstab));

        final SkillAugment axeOnly = build(AugmentTarget.AXE);
        assertTrue(axeOnly.appliesTo(fireBlast));
        assertFalse(axeOnly.appliesTo(swordSkill));

        final SkillAugment meteor = skill(Role.MAGE, FireBlast.class, SkillType.AXE);
        assertTrue(meteor.appliesTo(fireBlast));
        assertFalse(meteor.appliesTo(swordSkill));
        // Another skill class, even one of the same name, slot and weapon, is not the target
        final IChampionsSkill namesake = skillMock(Skill.class, Role.MAGE, SkillType.AXE);
        when(namesake.getName()).thenReturn("Fire Blast");
        assertFalse(meteor.appliesTo(namesake));
    }

    @Test
    @DisplayName("reads its values and reroll weight from config, saving the defaults it doesn't find")
    void load() {
        final Map<String, Object> saved = new HashMap<>();
        saved.put("swiftness.tiers.2.cooldown-reduction", 0.5);
        // A server's file may still have the drop weight augments used to have; it is ignored
        saved.put("swiftness.drop-weight", 7);
        saved.put("swiftness.enabled", false);

        final AugmentState state = AugmentState.read(SWIFTNESS, mapConfig(saved), true, path -> {
            throw new AssertionError(path);
        });

        assertEquals(0.5, state.value(AugmentValueKeys.COOLDOWN_REDUCTION, 2));
        assertEquals(0.16, state.value(AugmentValueKeys.COOLDOWN_REDUCTION, 3));
        assertEquals(List.of(0.5), state.values(2));
        assertEquals(80, state.rerollWeight());
        assertFalse(state.enabled());
        assertFalse(state.obtainable());
        assertEquals(0.16, saved.get("swiftness.tiers.3.cooldown-reduction"));
        assertEquals(80, saved.get("swiftness.reroll-weight"));
        assertEquals(0.12, SWIFTNESS.defaultValue(AugmentValueKeys.COOLDOWN_REDUCTION, 2),
                "the augment itself keeps its default");
    }

    @Test
    @DisplayName("keeps a multiplier on the side of 1 its description is worded for, using the default otherwise")
    void multiplierKeepsItsDirection() {
        final Map<String, Object> saved = new HashMap<>();
        saved.put("bellow.tiers.1.radius-multiplier", 0.8);
        saved.put("concentrated.tiers.1.radius-multiplier", 0.5);
        final SkillAugment bellow = SkillAugment.builder(AugmentId.of("bellow"), "Bellow", AugmentKind.SKILL_OVERRIDE,
                ItemRarity.LEGENDARY, 1).value(AugmentValueKeys.RADIUS_MULTIPLIER, 1.5).rerollWeight(10).build();
        final SkillAugment concentrated = SkillAugment.builder(AugmentId.of("concentrated"), "Concentrated",
                        AugmentKind.GENERIC_OVERRIDE, ItemRarity.LEGENDARY, 1)
                .value(AugmentValueKeys.RADIUS_MULTIPLIER, 0.65).rerollWeight(40).build();

        final List<String> rejected = new ArrayList<>();
        assertEquals(1.5, AugmentState.read(bellow, mapConfig(saved), true, rejected::add)
                .value(AugmentValueKeys.RADIUS_MULTIPLIER, 1));
        assertEquals(List.of("bellow.tiers.1.radius-multiplier"), rejected);
        rejected.clear();
        assertEquals(0.5, AugmentState.read(concentrated, mapConfig(saved), true, rejected::add)
                .value(AugmentValueKeys.RADIUS_MULTIPLIER, 1));
        assertEquals(List.of(), rejected);
    }

    @Test
    @DisplayName("writes its values in lore without trailing zeros")
    void formats() {
        assertEquals("16%", AugmentValue.Format.PERCENT.text(0.16));
        assertEquals("7.5%", AugmentValue.Format.PERCENT.text(0.075));
        assertEquals("20%", AugmentValue.Format.MULTIPLIER.text(1.2));
        assertEquals("35%", AugmentValue.Format.MULTIPLIER.text(0.65));
        assertEquals("100%", AugmentValue.Format.MULTIPLIER.text(2));
        assertEquals("+50%", AugmentValue.Format.MULTIPLIER.signedText(1.5));
        assertEquals("-35%", AugmentValue.Format.MULTIPLIER.signedText(0.65));
        assertEquals("16%", AugmentValue.Format.PERCENT.signedText(0.16));
        assertEquals("0.5s", AugmentValue.Format.SECONDS.text(0.5));
        assertEquals("3", AugmentValue.Format.NUMBER.text(3));
        assertEquals("135°", AugmentValue.Format.DEGREES.text(135));
    }

    static AugmentConfig mapConfig(Map<String, Object> saved) {
        return new AugmentConfig() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T get(String path, T defaultValue, Class<T> type) {
                return (T) saved.computeIfAbsent(path, key -> defaultValue);
            }
        };
    }

    private static SkillAugment build(AugmentTarget target) {
        return SkillAugment.builder(AugmentId.of("test"), "Test", AugmentKind.STAT, ItemRarity.COMMON,
                1).target(target).build();
    }

    private static SkillAugment skill(Role role, Class<? extends Skill> skill, SkillType type) {
        return SkillAugment.builder(AugmentId.of("test"), "Test", AugmentKind.SKILL_OVERRIDE, ItemRarity.EPIC, 1)
                .skill(role, skill, type).build();
    }

    private static IChampionsSkill skillMock(Class<? extends IChampionsSkill> skillClass, Role role, SkillType type,
                                             SkillTag... tags) {
        final IChampionsSkill skill = mock(skillClass);
        when(skill.getClassType()).thenReturn(role);
        when(skill.getType()).thenReturn(type);
        final Set<SkillTag> tagSet = tags.length == 0 ? Set.of() : EnumSet.copyOf(List.of(tags));
        when(skill.getSkillTags()).thenReturn(tagSet);
        when(skill.hasSkillTag(org.mockito.ArgumentMatchers.any())).thenAnswer(
                invocation -> tagSet.contains(invocation.<SkillTag>getArgument(0)));
        return skill;
    }
}
