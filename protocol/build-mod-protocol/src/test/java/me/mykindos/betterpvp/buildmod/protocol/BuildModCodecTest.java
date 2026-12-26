package me.mykindos.betterpvp.buildmod.protocol;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Messages between the build mod and our servers")
class BuildModCodecTest {

    @Test
    @DisplayName("every message arrives as it was sent")
    void roundTrips() {
        final Datapoint datapoint = new Datapoint("1", "ship_berth", "ship_berth", Shape.PERSPECTIVE,
                List.of(new Datapoint.Position(-1.5, 64, 2)), 90, 0, Map.of("id", "north"));
        final List<Object> messages = List.of(new Hello(3), new Press(Press.LEAVE),
                new Buttons(List.of(new Buttons.Button(Press.LEAVE, "minecraft:oak_door", "Verlassen"))),
                new OpenScreen(OpenScreen.BUILDS), new FindBuilds("spawn", 50), new EnterBuild("spawn"),
                new CreateBuild("New spawn", "spawn"), new CreateBuild("New spawn", null),
                new StartUpload(1, "ship.schem", 2), new UploadStatus(1, UploadStatus.REFUSED, 2, "Too big"), new FindUploads(),
                new Uploads(List.of(new Uploads.Upload("a", "ship", Uploads.Upload.SCHEMATIC, 2)), true), new LoadUpload("a"),
                new PublishOptions("New spawn", List.of(new PublishOptions.Place("Spawn", "Old spawn", List.of(new PublishOptions.Datapoint("arrival", true)))),
                        List.of(new MissingModel("lamp", MissingModel.NOT_IN_PACK))),
                new PublishBuild("New spawn", "Spawn"), new PublishBuild("New spawn", null),
                new DatapointTypeList(List.of(DatapointType.builder().id("dock").shape(Shape.BOX).build())),
                new FindDatapoints(), new Datapoints(true, List.of("dock"), List.of(datapoint)), new PutDatapoint(1, datapoint), new DatapointChanged(datapoint),
                new DatapointAnswer(1, "Id is missing", "id"), new RemoveDatapoint("1"), new DatapointRemoved("1"),
                new AimModel(datapoint, 2.5), new AimModel(null, 0), new FindAnimations("lamp"), new ModelAnimations("lamp", List.of("swing")),
                new FindModelMotion("lamp", null), new FindModelMotion("lamp", "swing"), new ModelMotion("lamp", "swing", 1.5F, 2, List.of("post"), "AA=="),
                new FindEffects(), new Effects(List.of("smoke")),
                new FindChoices("shown_item", "item", "sword"), new Choices("shown_item", "item", "sword", 1, List.of("iron_sword")),
                new FindPicture("spawn"), BuildPicture.of("spawn", 5, new byte[]{1, 2}),
                new BuildPage("spawn", 50, 51, 1, 7, "spawn", List.of(new BuildPage.Build("spawn", List.of("Mira"), true, true, 5))));
        for (Object message : messages) {
            assertEquals(Optional.of(message), BuildModCodec.decode(BuildModCodec.encode(message)));
        }
    }

    @Test
    @DisplayName("the bytes of a file arrive as they were sent")
    void fileParts() {
        final UploadPart part = UploadPart.decode(UploadPart.encode(7, new byte[]{1, -2, 3})).orElseThrow();
        assertEquals(7, part.getId());
        assertArrayEquals(new byte[]{1, -2, 3}, part.getBytes());
        assertEquals(Optional.empty(), UploadPart.decode(new byte[4]));
    }

    @Test
    @DisplayName("the blocks of a structure arrive as they were sent, unless they don't fit its size")
    void structureBlocks() {
        final short[] blocks = {0, 1, 2, (short) 40_000};
        assertArrayEquals(blocks, structure(2, 1, 2, StructureBlocks.pack(blocks)).unpack().orElseThrow());
        assertEquals(Optional.empty(), structure(2, 2, 2, StructureBlocks.pack(blocks)).unpack());
        assertEquals(Optional.empty(), structure(2, 0, 2, StructureBlocks.pack(blocks)).unpack());
        assertEquals(Optional.empty(), structure(1 << 20, 1 << 20, 1 << 24, StructureBlocks.pack(blocks)).unpack());
        assertEquals(Optional.empty(), structure(2, 1, 2, "%").unpack());
        assertEquals(Optional.empty(), structure(2, 1, 2, "AAAA").unpack());
        assertEquals(Optional.empty(), structure(2, 1, 2, null).unpack());
    }

    /** What comes out of a message. */
    private static StructureBlocks structure(int width, int height, int length, String blocks) {
        return (StructureBlocks) BuildModCodec.decode(BuildModCodec.encode(new StructureBlocks("ship1", width, height, length, 0, 1, 0, 90,
                List.of("minecraft:stone"), blocks))).orElseThrow();
    }

    @Test
    @DisplayName("how a model moves arrives as it was sent, unless it doesn't fit its bones")
    void modelMotions() {
        final float[] numbers = new float[2 * ModelMotion.NUMBERS];
        numbers[3] = -1.5F;
        numbers[19] = 64;
        assertArrayEquals(numbers, motion(2, List.of("post"), ModelMotion.pack(numbers)).unpack().orElseThrow());
        assertEquals(Optional.empty(), motion(3, List.of("post"), ModelMotion.pack(numbers)).unpack());
        assertEquals(Optional.empty(), motion(2, List.of("post", "top"), ModelMotion.pack(numbers)).unpack());
        assertEquals(Optional.empty(), motion(0, List.of("post"), ModelMotion.pack(numbers)).unpack());
        assertEquals(Optional.empty(), motion(1 << 30, List.of("post"), ModelMotion.pack(numbers)).unpack());
        assertEquals(Optional.empty(), motion(2, null, ModelMotion.pack(numbers)).unpack());
        assertEquals(Optional.empty(), motion(2, List.of("post"), "%").unpack());
        assertEquals(Optional.empty(), motion(2, List.of("post"), "AAAA").unpack());
        assertEquals(Optional.empty(), motion(2, List.of("post"), null).unpack());
    }

    private static ModelMotion motion(int moments, List<String> bones, String places) {
        return new ModelMotion("lamp", null, 1, moments, bones, places);
    }

    @Test
    @DisplayName("fields from a newer version are skipped")
    void skipsNewFields() {
        assertEquals(Optional.of(new Press("leave")), decode("{'type':'press','action':'leave','new':{'a':1}}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "x", "[]", "null", "{}", "{'type':'unknown'}", "{'type':[]}", "{'type':{}}", "{'type':null}",
            "{'type':'hello','protocol':'x'}", "{'type':'press','action':{}}"})
    @DisplayName("anything else counts as no message")
    void refusesBrokenOnes(String text) {
        assertEquals(Optional.empty(), decode(text));
    }

    private static Optional<Object> decode(String json) {
        return BuildModCodec.decode(json.getBytes(StandardCharsets.UTF_8));
    }
}
