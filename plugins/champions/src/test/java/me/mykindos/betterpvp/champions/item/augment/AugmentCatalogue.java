package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinAugments;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteAugments;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageAugments;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockAugments;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every augment Champions binds, for tests that need the catalogue without booting the plugin: the generic augments
 * and each class's, read from their catalogue classes.
 * <p>
 * {@code SkillAugmentBindingsTest} and {@code SkillAugmentRegistryTest} check that the real component registers
 * exactly these, so a new class's catalogue fails them until it is listed here too.
 */
public final class AugmentCatalogue {

    private AugmentCatalogue() {
    }

    /**
     * @return every augment, in the order the registry registers them
     */
    public static List<SkillAugment> all() {
        final List<SkillAugment> augments = new ArrayList<>();
        augments.addAll(GenericAugments.all());
        augments.addAll(AssassinAugments.all());
        augments.addAll(BruteAugments.all());
        augments.addAll(KnightAugments.all());
        augments.addAll(MageAugments.all());
        augments.addAll(RangerAugments.all());
        augments.addAll(WarlockAugments.all());
        augments.sort(SkillAugmentRegistry.ORDER);
        return augments;
    }

    /**
     * @return every augment, by id
     */
    public static Map<String, SkillAugment> byId() {
        final Map<String, SkillAugment> augments = new LinkedHashMap<>();
        all().forEach(augment -> augments.put(augment.getId(), augment));
        return augments;
    }
}
