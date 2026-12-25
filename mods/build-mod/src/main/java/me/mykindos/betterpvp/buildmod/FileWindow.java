package me.mykindos.betterpvp.buildmod;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

/** The computer's own window to pick files in. The game goes on while it is open. */
@UtilityClass
class FileWindow {

    /** One for every window, since it can't be freed while the thread it was called on is still in it. */
    private static final SDL_DialogFileCallback ANSWER = SDL_DialogFileCallback.create((window, list, filter) -> {
        final List<Path> paths = list == MemoryUtil.NULL ? null : read(list);
        // It can come from any thread
        Minecraft.getInstance().schedule(() -> FileWindow.OPEN.remove(window).accept(paths));
    });
    /** What waits for each open window, by its number. */
    private static final Map<Long, Consumer<@Nullable List<Path>>> OPEN = new HashMap<>();
    private static long last;

    /** What is picked is null when the computer has no such window, and empty when nothing was picked. */
    static void folder(Consumer<@Nullable List<Path>> picked) {
        OPEN.put(++last, picked);
        SDLDialog.SDL_ShowOpenFolderDialog(ANSWER, last, game(), (CharSequence) null, false);
    }

    /** The endings are without a dot and apart by a semicolon. */
    static void files(String endings, Consumer<@Nullable List<Path>> picked) {
        // They have to stay until the window is closed
        final ByteBuffer pattern = MemoryUtil.memUTF8(endings);
        final SDL_DialogFileFilter.Buffer filter = SDL_DialogFileFilter.calloc(1);
        filter.get(0).name(pattern).pattern(pattern);
        OPEN.put(++last, paths -> {
            filter.free();
            MemoryUtil.memFree(pattern);
            picked.accept(paths);
        });
        SDLDialog.SDL_ShowOpenFileDialog(ANSWER, last, game(), filter, (CharSequence) null, true);
    }

    private static long game() {
        return Minecraft.getInstance().getWindow().handle();
    }

    /** The list ends with a null. */
    private static List<Path> read(long list) {
        final List<Path> paths = new ArrayList<>();
        for (long at = list; MemoryUtil.memGetAddress(at) != MemoryUtil.NULL; at += Long.BYTES) {
            paths.add(Path.of(MemoryUtil.memUTF8(MemoryUtil.memGetAddress(at))));
        }
        return paths;
    }
}
