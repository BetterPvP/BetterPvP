package me.mykindos.betterpvp.structure;

import com.sk89q.worldedit.util.concurrency.LazyReference;
import com.sk89q.worldedit.world.block.BaseBlock;
import org.enginehub.linbus.format.snbt.LinStringIO;
import org.enginehub.linbus.tree.LinCompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BlockLooksTest {

    @Test
    void keepsTheTextOfASign() {
        final byte[] looks = looks("{id:'minecraft:sign',is_waxed:1b,x:3,"
                + "front_text:{color:'red',messages:['Dock','','','']}}");

        final LinCompoundTag sign = BlockLooks.read(looks);
        assertEquals(tag("{color:'red',messages:['Dock','','','']}"), sign.value().get("front_text"));
        assertEquals(tag("{id:'minecraft:sign',is_waxed:1b,front_text:{color:'red',messages:['Dock','','','']}}"), sign);
    }

    @Test
    void keepsTheSkinOfAHead() {
        final String head = "{id:'minecraft:skull',profile:{id:[I;1,2,3,4],properties:[{name:'textures',value:'abc'}]}}";

        assertEquals(tag(head), BlockLooks.read(looks(head)));
    }

    @Test
    void looksTheSameWhateverTheOrder() {
        assertArrayEquals(looks("{is_waxed:0b,front_text:{messages:['a','','',''],color:'red'},id:'minecraft:sign'}"),
                looks("{id:'minecraft:sign',front_text:{color:'red',messages:['a','','','']},is_waxed:0b}"));
    }

    @Test
    void leavesItemsOut() {
        assertNull(looks("{id:'minecraft:chest',Items:[{Slot:0b,id:'minecraft:diamond',count:64}]}"));
        assertNull(looks("{id:'minecraft:sign'}"));
        assertEquals(tag("{id:'minecraft:decorated_pot',sherds:['minecraft:brick']}"), BlockLooks.read(
                looks("{id:'minecraft:decorated_pot',sherds:['minecraft:brick'],item:{id:'minecraft:diamond',count:1}}")));
    }

    @Test
    void aBlockWithoutDataHasNone() {
        final BaseBlock stone = mock(BaseBlock.class);
        assertNull(BlockLooks.of(stone));

        final LinCompoundTag tag = tag("{id:'minecraft:sign',is_waxed:1b}");
        final BaseBlock sign = mock(BaseBlock.class);
        when(sign.getNbtReference()).thenReturn(LazyReference.computed(tag));
        assertEquals(tag, BlockLooks.read(BlockLooks.of(sign)));
    }

    private static byte[] looks(String block) {
        return BlockLooks.of(tag(block));
    }

    private static LinCompoundTag tag(String snbt) {
        return LinStringIO.readFromStringUsing(snbt, LinCompoundTag::readFrom);
    }
}
