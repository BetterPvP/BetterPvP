package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.TagStringIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Taking commands out of the game's data")
class CommandCleanerTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '\0', value = {
            "a block in a world | {palette:[{Name:\"minecraft:chain_command_block\",Properties:{facing:\"up\"}},{Name:\"minecraft:stone\"}]} | {palette:[{Name:\"minecraft:air\"},{Name:\"minecraft:stone\"}]}",
            "its command | {block_entities:[{id:\"minecraft:command_block\",Command:\"op me\"},{id:\"minecraft:chest\"}]} | {block_entities:[{id:\"minecraft:chest\"}]}",
            "a schematic's command | {BlockEntities:[{Id:\"minecraft:repeating_command_block\"}]} | {BlockEntities:[]}",
            "a minecart that something rides on | {entities:[{id:\"minecraft:minecart\",Passengers:[{id:\"minecraft:command_block_minecart\"}]}]} | {entities:[{id:\"minecraft:minecart\",Passengers:[]}]}",
            "a spawner of minecarts | {SpawnData:{entity:{id:\"command_block_minecart\"}}} | {SpawnData:{}}",
            "an item in a chest | {Items:[{Slot:0b,id:\"minecraft:command_block\"},{Slot:1b,id:\"minecraft:stone\"}]} | {Items:[{Slot:1b,id:\"minecraft:stone\"}]}",
            "an item in a shulker box | {c:[{slot:0,item:{id:\"command_block\"}},{slot:1,item:{id:\"stone\"}}]} | {c:[{slot:1,item:{id:\"stone\"}}]}",
            "blocks of a chunk | {palette:[{\"\":\"minecraft:stone\"},{id:\"minecraft:command_block\",properties:{facing:\"up\"}},{\"\":\"minecraft:command_block\"}]} | {palette:[{\"\":\"minecraft:stone\"},{id:\"minecraft:air\"},{\"\":\"minecraft:air\"}]}",
            "blocks without properties | {palette:[\"minecraft:command_block\",\"minecraft:stone\"]} | {palette:[\"minecraft:air\",\"minecraft:stone\"]}",
            "blocks of an older chunk | {palette:[{Name:\"minecraft:command_block\",Properties:{facing:\"up\"}}]} | {palette:[{Name:\"minecraft:air\"}]}",
            "an item that is only its id | {c:[{slot:0,item:\"minecraft:command_block\"}]} | {c:[]}",
            "a sign with a dialog | {messages:[{click_event:{action:\"show_dialog\",dialog:{action:{type:\"run_command\"}}}}]} | {messages:[{}]}",
            "a sign | {messages:[{text:\"Hi\",click_event:{action:\"run_command\",command:\"op me\"}}]} | {messages:[{text:\"Hi\"}]}",
            "a sign that opens a page | {messages:[{click_event:{action:\"open_url\",url:\"https://x.y\"}}]} | {messages:[{click_event:{action:\"open_url\",url:\"https://x.y\"}}]}",
            "an older sign | {Text1:'[{\"text\":\"Hi\",\"clickEvent\":{\"action\":\"run_command\",\"value\":\"op me\"}}]'} | {Text1:'[{\"text\":\"Hi\"}]'}",
            "one that hides it | {Text1:'{\"extra\":[{\"clickEvent\":{\"action\":\"\\\\u0072un_command\"}}]}'} | {Text1:'{\"extra\":[{}]}'}",
            "words about commands | {Text1:'run_command [',Name:\"minecraft:stone\"} | {Text1:'run_command [',Name:\"minecraft:stone\"}"
    })
    void cleans(String what, String before, String after) throws IOException {
        assertEquals(read(after), CommandCleaner.clean(read(before)));
    }

    private static CompoundBinaryTag read(String text) throws IOException {
        return TagStringIO.tagStringIO().asCompound(text.strip());
    }
}
