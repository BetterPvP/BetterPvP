package me.mykindos.betterpvp.core.utilities.model;

import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The chances a weighed list reports for each element, and whether drawing from it follows them. Loot tables draw from
 * these lists, so the reported and the real chances must agree.
 */
class WeighedListChancesTest {

    private static final int DRAWS = 20_000;
    private static final double TOLERANCE = 0.03;

    @Test
    void eachElementsReportedChanceIsItsCategorysShareTimesItsShareInside() {
        final WeighedList<String> list = new WeighedList<>();
        list.add(3, 1, "common-a");
        list.add(3, 3, "common-b");
        list.add(1, 1, "rare");

        final Map<String, Float> chances = list.getAbsoluteElementChances();

        assertEquals(0.75f * 0.25f, chances.get("common-a"), 1e-6);
        assertEquals(0.75f * 0.75f, chances.get("common-b"), 1e-6);
        assertEquals(0.25f, chances.get("rare"), 1e-6);
    }

    @Test
    void theChancesAreWrittenOutRarestFirst() {
        final WeighedList<String> list = new WeighedList<>();
        list.add(1, 1, "a");
        list.add(1, 3, "b");
        list.add(3, 2, "c");

        assertEquals("a: 6.25%\nb: 18.75%\nc: 75.0%", list.getAbsoluteElementChances(String::valueOf));
    }

    @Test
    void theFullChancesGiveEachCategoryAndTheShareOfEachElementInside() {
        final WeighedList<String> list = new WeighedList<>();
        list.add(1, 1, "a");
        list.add(1, 3, "b");
        list.add(3, 2, "c");

        final Map<Integer, Float> categories = new HashMap<>();
        final Map<String, Float> inside = new HashMap<>();
        list.getFullChances().forEach((category, elements) -> {
            categories.put(category.getKey(), category.getValue());
            inside.putAll(elements);
        });

        assertEquals(Map.of(1, 0.25f, 3, 0.75f), categories);
        assertEquals(Map.of("a", 0.25f, "b", 0.75f, "c", 1f), inside);
        assertEquals("Category (1): 25.0%\n\ta: 25.0%\n\tb: 75.0%\nCategory (3): 75.0%\n\tc: 100.0%",
                list.getFullChances(String::valueOf));
    }

    @Test
    void theFullChancesSurviveAGarbageCollection() {
        final WeighedList<String> list = new WeighedList<>();
        list.add(1, 1, new String("a"));
        list.add(3, 1, new String("b"));

        final Map<KeyValue<Integer, Float>, Map<String, Float>> chances = list.getFullChances();
        // Nothing but the map holds its keys, so the chances must stay put once a collection has run.
        final WeakReference<Object> sentinel = new WeakReference<>(new Object());
        for (int attempt = 0; attempt < 100 && sentinel.get() != null; attempt++) {
            System.gc();
        }
        assertNull(sentinel.get(), "no garbage collection ran");

        assertEquals(2, chances.size());
        chances.values().forEach(inside -> assertEquals(1, inside.size()));
    }

    @Test
    void iteratingGoesThroughEveryElement() {
        final WeighedList<String> list = new WeighedList<>();
        list.add(1, 1, "a");
        list.add(2, 1, "b");

        final Set<String> seen = new HashSet<>();
        list.forEach(seen::add);

        assertEquals(Set.of("a", "b"), seen);
    }

    @Test
    void categoriesAreDrawnInProportionToTheirWeights() {
        final WeighedList<String> list = new WeighedList<>();
        list.add(1, 1, "rare");
        list.add(3, 1, "common");

        final Map<String, Double> drawn = draw(list);

        assertEquals(0.25, drawn.get("rare"), TOLERANCE);
        assertEquals(0.75, drawn.get("common"), TOLERANCE);
    }

    @Test
    @Disabled("CLANS-264: random(weight) compares with <=, so the first weight it checks wins one roll too many")
    void elementsInACategoryAreDrawnInProportionToTheirWeights() {
        final WeighedList<String> list = new WeighedList<>();
        list.add(1, 1, "light");
        list.add(1, 3, "heavy");

        final Map<String, Double> drawn = draw(list);

        assertEquals(0.25, drawn.get("light"), TOLERANCE);
        assertEquals(0.75, drawn.get("heavy"), TOLERANCE);
    }

    @Test
    @Disabled("CLANS-264: elements sharing a weight split one share of it instead of each having it")
    void elementsWithTheSameWeightEachGetThatWeight() {
        final WeighedList<String> list = new WeighedList<>();
        list.add(1, 1, "a");
        list.add(1, 1, "b");
        list.add(1, 2, "c");

        final Map<String, Double> drawn = draw(list);
        final Map<String, Float> reported = list.getAbsoluteElementChances();

        for (String element : Set.of("a", "b", "c")) {
            assertEquals(reported.get(element), drawn.get(element), TOLERANCE, element);
        }
    }

    @Test
    void aCopyIsIndependentOfItsSource() {
        final WeighedList<String> source = new WeighedList<>();
        source.add(1, 1, "kept");

        final WeighedList<String> copy = new WeighedList<>(source);
        source.add(1, 1, "added later");

        assertNotSame(source.getMap(), copy.getMap());
        assertEquals(1, copy.size());
        assertEquals(2, source.size());
    }

    @Test
    void sizeCountsEveryElementAndClearEmptiesIt() {
        final WeighedList<String> list = new WeighedList<>();
        list.add(5, 2, "a");
        list.add(5, 2, "b");
        list.add(1, 1, "c");

        assertEquals(3, list.size());
        assertEquals(6, list.getTotalCategoryWeights());
        assertTrue(list.getElements().containsAll(Set.of("a", "b", "c")));

        list.clear();

        assertEquals(0, list.size());
    }

    private static Map<String, Double> draw(WeighedList<String> list) {
        final Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < DRAWS; i++) {
            counts.merge(list.random(), 1, Integer::sum);
        }
        final Map<String, Double> shares = new HashMap<>();
        counts.forEach((element, count) -> shares.put(element, count / (double) DRAWS));
        return shares;
    }
}
