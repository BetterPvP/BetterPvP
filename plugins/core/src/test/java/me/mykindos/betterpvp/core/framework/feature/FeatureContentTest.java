package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.block.SmartBlock;
import me.mykindos.betterpvp.core.tips.Tip;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class FeatureContentTest {

    @Test
    void aCollectionAddsTheSameContentAsVarargs() {
        final Tip first = mock(Tip.class);
        final Tip second = mock(Tip.class);

        final FeatureContent fromCollection = FeatureContent.builder().tips(List.of(first, second)).build();
        final FeatureContent fromVarargs = FeatureContent.builder().tips(first, second).build();

        assertEquals(List.of(first, second), fromCollection.getTips());
        assertEquals(fromVarargs.getTips(), fromCollection.getTips());
    }

    @Test
    void collectionAndVarargsCallsAccumulateInOrder() {
        final SmartBlock first = mock(SmartBlock.class);
        final SmartBlock second = mock(SmartBlock.class);
        final SmartBlock third = mock(SmartBlock.class);

        final FeatureContent content = FeatureContent.builder()
                .smartBlocks(first)
                .smartBlocks(Set.of(second))
                .smartBlocks(List.of(third))
                .build();

        assertEquals(List.of(first, second, third), content.getSmartBlocks());
    }

}
