package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillTag;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Whether a behaviour override can go on an item depends on the bound overrides. Recipe lookups ask for every socket
 * recipe and each check asks for every skill, so the bound set must be read once, not rebuilt on every check.
 */
@DisplayName("Where an augment is usable")
class SkillAugmentUsabilityTest {

    /** Wraps every movement active. */
    private static final SkillAugment AFTERIMAGE = SkillAugment.builder(AugmentId.of("afterimage"), "Afterimage",
                    AugmentKind.GENERIC_OVERRIDE, ItemRarity.RARE, 2)
            .target(AugmentTarget.ACTIVE).requires(SkillTag.MOVEMENT)
            .rewrites((skill, own) -> own instanceof SkillInteraction<?>).rerollWeight(1).build();

    /** The same kind of augment, but nothing implements it. */
    private static final SkillAugment UNBOUND = SkillAugment.builder(AugmentId.of("unbound"), "Unbound",
                    AugmentKind.GENERIC_OVERRIDE, ItemRarity.RARE, 2)
            .target(AugmentTarget.ACTIVE).requires(SkillTag.MOVEMENT).rerollWeight(1).build();

    private final Skill blink = blink();
    private final AtomicInteger reads = new AtomicInteger();
    private final Supplier<List<SkillOverride>> overrides = () -> {
        reads.incrementAndGet();
        return List.of(SkillOverride.of(AFTERIMAGE.getAugmentId(), (base, tier) -> base));
    };
    private final SkillInteraction<?> blinkInteraction = interaction(blink);
    private final SkillAugmentUsability usability = new SkillAugmentUsability(() -> List.of(blink),
            skill -> skill == blink ? blinkInteraction : null, overrides);

    @Test
    @DisplayName("an override is usable on the weapon of a skill it can replace, and only where one is bound")
    void usableWhereAnOverrideIsBound() {
        assertTrue(usability.usableOnWeapon(AFTERIMAGE, SkillType.AXE));
        assertFalse(usability.usableOnWeapon(AFTERIMAGE, SkillType.SWORD));
        assertFalse(usability.usableOnWeapon(UNBOUND, SkillType.AXE));
    }

    @Test
    @DisplayName("an override is usable only on skills its augment rewrites")
    void usableWhereItsAugmentRewrites() {
        final SkillAugment pickyAfterimage = SkillAugment.builder(AFTERIMAGE.getAugmentId(), "Afterimage",
                        AugmentKind.GENERIC_OVERRIDE, ItemRarity.RARE, 2)
                .target(AugmentTarget.ACTIVE).requires(SkillTag.MOVEMENT)
                .rewrites((skill, own) -> false).rerollWeight(1).build();
        assertFalse(usability.usableOnWeapon(pickyAfterimage, SkillType.AXE));

        final SkillAugmentUsability offInteractions = new SkillAugmentUsability(() -> List.of(blink),
                skill -> null, overrides);
        assertFalse(offInteractions.usableOnWeapon(AFTERIMAGE, SkillType.AXE), "a skill not on interactions");
    }

    @Test
    @DisplayName("the bound overrides are read once, however many checks ask")
    void overridesAreReadOnce() {
        assertEquals(0, reads.get(), "nothing is read before the first check");
        for (int i = 0; i < 100; i++) {
            usability.usableOnWeapon(AFTERIMAGE, SkillType.AXE);
            usability.usableOnWeapon(UNBOUND, SkillType.AXE);
            usability.usableOnArmor(AFTERIMAGE, Role.ASSASSIN);
        }
        assertEquals(1, reads.get());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static SkillInteraction<?> interaction(Skill skill) {
        final SkillInteraction interaction = mock(SkillInteraction.class);
        when(interaction.getSkill()).thenReturn(skill);
        return interaction;
    }

    private static Skill blink() {
        final Skill skill = mock(Blink.class);
        when(skill.getName()).thenReturn("Blink");
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        when(skill.getType()).thenReturn(SkillType.AXE);
        for (SkillTag tag : SkillTag.values()) {
            when(skill.hasSkillTag(tag)).thenReturn(tag == SkillTag.MOVEMENT);
        }
        return skill;
    }
}
