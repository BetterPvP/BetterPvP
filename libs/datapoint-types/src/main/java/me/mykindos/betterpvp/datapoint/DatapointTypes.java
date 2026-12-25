package me.mykindos.betterpvp.datapoint;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.experimental.UtilityClass;

/** The file with every type, which the build writes and the build server reads. */
@UtilityClass
public class DatapointTypes {

    /**
     * Writes the types of every plugin to a file.
     *
     * @param arguments the file, and then each class with a {@code TYPES} list
     */
    public static void main(String[] arguments) throws IOException, ReflectiveOperationException {
        final List<DatapointType> types = new ArrayList<>();
        final Set<String> ids = new HashSet<>();
        for (String owner : List.of(arguments).subList(1, arguments.length)) {
            for (Object type : (List<?>) Class.forName(owner).getField("TYPES").get(null)) {
                types.add((DatapointType) type);
                if (!ids.add(((DatapointType) type).getId())) {
                    throw new IllegalArgumentException("Two datapoint types have the id " + ((DatapointType) type).getId());
                }
            }
        }
        Files.writeString(Path.of(arguments[0]), new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(types));
    }

    public static List<DatapointType> read(Reader file) {
        return List.of(new Gson().fromJson(file, DatapointType[].class));
    }
}
