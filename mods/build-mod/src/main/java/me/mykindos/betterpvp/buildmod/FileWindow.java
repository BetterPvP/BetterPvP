package me.mykindos.betterpvp.buildmod;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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

    /** What is picked is null when the computer has no such window, and empty when nothing was picked. */
    static void folder(Consumer<@Nullable List<Path>> picked) {
        SDLDialog.SDL_ShowOpenFolderDialog(answer(picked, () -> { }), MemoryUtil.NULL, window(), (CharSequence) null, false);
    }

    /** The endings are without a dot and apart by a semicolon. */
    static void files(String endings, Consumer<@Nullable List<Path>> picked) {
        // They have to stay until the window is closed
        final ByteBuffer pattern = MemoryUtil.memUTF8(endings);
        final SDL_DialogFileFilter.Buffer filter = SDL_DialogFileFilter.calloc(1);
        filter.get(0).name(pattern).pattern(pattern);
        SDLDialog.SDL_ShowOpenFileDialog(answer(picked, () -> {
            filter.free();
            MemoryUtil.memFree(pattern);
        }), MemoryUtil.NULL, window(), filter, (CharSequence) null, true);
    }

    private static long window() {
        return Minecraft.getInstance().getWindow().handle();
    }

    private static SDL_DialogFileCallback answer(Consumer<@Nullable List<Path>> picked, Runnable free) {
        final SDL_DialogFileCallback[] self = new SDL_DialogFileCallback[1];
        self[0] = SDL_DialogFileCallback.create((data, list, filter) -> {
            final List<Path> paths = list == MemoryUtil.NULL ? null : read(list);
            // It can come from any thread, and can't be freed while it runs
            Minecraft.getInstance().schedule(() -> {
                self[0].free();
                free.run();
                picked.accept(paths);
            });
        });
        return self[0];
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
