package me.mykindos.betterpvp.core.vote;

import me.mykindos.betterpvp.core.item.ItemKey;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VotingCratesFeatureTest {

    /** Core's item scan skips the vote package's items once the feature takes them, so one it leaves out is lost. */
    @Test
    void theFeatureBuildsEveryItemInTheVotePackage() {
        final String pkg = VotingCratesFeature.class.getPackageName();
        final Set<String> found = new Reflections(pkg).getTypesAnnotatedWith(ItemKey.class).stream()
                .filter(type -> type.getPackageName().startsWith(pkg))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = Arrays.stream(VotingCratesFeature.class.getDeclaredConstructors())
                .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

}
