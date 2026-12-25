package me.mykindos.betterpvp.buildmod.protocol;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Messages between the build mod and our servers")
class BuildModCodecTest {

    @Test
    @DisplayName("every message arrives as it was sent")
    void roundTrips() {
        final List<Object> messages = List.of(new Hello(3), new Press(Press.LEAVE),
                new Buttons(List.of(new Buttons.Button(Press.LEAVE, "minecraft:oak_door", "Verlassen"))),
                new OpenScreen(OpenScreen.BUILDS), new FindBuilds("spawn", 50), new EnterBuild("spawn"),
                new CreateBuild("New spawn", "spawn"), new CreateBuild("New spawn", null),
                new StartUpload(1, "ship.schem", 2), new UploadStatus(1, UploadStatus.REFUSED, 2, "Too big"), new FindUploads(),
                new Uploads(List.of(new Uploads.Upload("a", "ship", Uploads.Upload.SCHEMATIC, 2)), true), new LoadUpload("a"),
                new PublishOptions("New spawn", List.of(new PublishOptions.Place("Spawn", "Old spawn", List.of(new PublishOptions.Datapoint("arrival", true))))),
                new PublishBuild("New spawn", "Spawn"), new PublishBuild("New spawn", null),
                new BuildPage("spawn", 50, 51, "spawn", List.of(new BuildPage.Build("spawn", List.of("Mira"), true, true))));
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
