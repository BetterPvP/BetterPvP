package me.mykindos.betterpvp.buildmod.protocol;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

/**
 * Turns messages into the bytes of a plugin message on {@link #CHANNEL} and back. Each is JSON with a {@code type}.
 * Readers skip types and fields they don't know, so a mod and a server of different ages still understand each other.
 */
public final class BuildModCodec {

    public static final String CHANNEL = "betterpvp:build";

    private static final Gson GSON = new Gson();
    private static final Map<String, Class<?>> TYPES = Map.ofEntries(
            Map.entry("hello", Hello.class),
            Map.entry("buttons", Buttons.class),
            Map.entry("press", Press.class),
            Map.entry("open-screen", OpenScreen.class),
            Map.entry("find-builds", FindBuilds.class),
            Map.entry("build-page", BuildPage.class),
            Map.entry("enter-build", EnterBuild.class),
            Map.entry("find-picture", FindPicture.class),
            Map.entry("build-picture", BuildPicture.class),
            Map.entry("create-build", CreateBuild.class),
            Map.entry("start-upload", StartUpload.class),
            Map.entry("upload-status", UploadStatus.class),
            Map.entry("find-uploads", FindUploads.class),
            Map.entry("uploads", Uploads.class),
            Map.entry("load-upload", LoadUpload.class),
            Map.entry("delete-upload", DeleteUpload.class),
            Map.entry("visit", Visit.class),
            Map.entry("publish-options", PublishOptions.class),
            Map.entry("publish-build", PublishBuild.class),
            Map.entry("find-structures", FindStructures.class),
            Map.entry("structures", Structures.class),
            Map.entry("enter-structure", EnterStructure.class),
            Map.entry("publish-structures", PublishStructures.class),
            Map.entry("create-plot", CreatePlot.class),
            Map.entry("resize-plot", ResizePlot.class),
            Map.entry("datapoint-types", DatapointTypeList.class),
            Map.entry("find-datapoints", FindDatapoints.class),
            Map.entry("datapoints", Datapoints.class),
            Map.entry("put-datapoint", PutDatapoint.class),
            Map.entry("datapoint-answer", DatapointAnswer.class),
            Map.entry("datapoint-changed", DatapointChanged.class),
            Map.entry("remove-datapoint", RemoveDatapoint.class),
            Map.entry("datapoint-removed", DatapointRemoved.class),
            Map.entry("find-choices", FindChoices.class),
            Map.entry("choices", Choices.class),
            Map.entry("go-to", GoTo.class),
            Map.entry("center", Center.class),
            Map.entry("noclip", Noclip.class),
            Map.entry("aim-model", AimModel.class),
            Map.entry("hide-models", HideModels.class),
            Map.entry("find-structure-blocks", FindStructureBlocks.class),
            Map.entry("structure-blocks", StructureBlocks.class),
            Map.entry("find-animations", FindAnimations.class),
            Map.entry("model-animations", ModelAnimations.class),
            Map.entry("find-model-motion", FindModelMotion.class),
            Map.entry("model-motion", ModelMotion.class),
            Map.entry("find-effects", FindEffects.class),
            Map.entry("effects", Effects.class),
            Map.entry("turn-into-models", TurnIntoModels.class));

    private BuildModCodec() {
    }

    public static byte[] encode(Object message) {
        final JsonObject json = GSON.toJsonTree(message).getAsJsonObject();
        json.addProperty("type", TYPES.entrySet().stream()
                .filter(type -> type.getValue() == message.getClass()).findAny().orElseThrow().getKey());
        return GSON.toJson(json).getBytes(StandardCharsets.UTF_8);
    }

    /** The message, or empty when it is broken or of a type this side doesn't know. Its fields can be null. */
    public static Optional<Object> decode(byte[] bytes) {
        try {
            final JsonObject json = GSON.fromJson(new String(bytes, StandardCharsets.UTF_8), JsonObject.class);
            if (json == null || !json.has("type")) {
                return Optional.empty();
            }
            final Class<?> type = TYPES.get(json.get("type").getAsString());
            return type == null ? Optional.empty() : Optional.of(GSON.fromJson(json, type));
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException broken) {
            return Optional.empty();
        }
    }
}
