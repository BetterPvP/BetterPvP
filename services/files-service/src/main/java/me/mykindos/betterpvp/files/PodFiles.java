package me.mykindos.betterpvp.files;

import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.UUID;
import java.util.List;

/**
 * Files in a container, read and written with the tools every image here has: {@code find} and {@code stat} to list,
 * {@code cat}, {@code tail} and {@code tar} to read, and {@code dd} to write. Every command runs without a shell and
 * takes an absolute path as an argument, so a name can't run anything or pass for an option.
 */
public final class PodFiles {

    private static final System.Logger LOG = System.getLogger(PodFiles.class.getName());

    /** How much of a file {@link #tail} shows, enough for the end of a log. */
    public static final int TAIL_BYTES = 256 * 1024;

    private final PodExec exec;

    public PodFiles(@NotNull PodExec exec) {
        this.exec = exec;
    }

    public record Entry(String name, boolean directory, boolean link, long size, long modifiedSeconds) {
    }

    /** What a folder holds, folders first, then by name. */
    public List<Entry> list(String pod, String container, String folder) throws IOException {
        final String path = normalize(folder);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        // The trailing slash lists the folder a link points to, rather than the link.
        exec.exec(pod, container, List.of("find", path.equals("/") ? "/" : path + "/", "-mindepth", "1",
                "-maxdepth", "1", "-exec", "stat", "-c", "%F|%s|%Y|%n", "{}", "+"), null, out);

        final List<Entry> entries = new ArrayList<>();
        for (String line : out.toString(StandardCharsets.UTF_8).split("\n")) {
            final String[] parts = line.split("\\|", 4);
            if (parts.length < 4) {
                continue;
            }
            final String name = parts[3].substring(parts[3].lastIndexOf('/') + 1);
            try {
                entries.add(new Entry(name, parts[0].equals("directory"), parts[0].equals("symbolic link"),
                        Long.parseLong(parts[1]), Long.parseLong(parts[2])));
            } catch (NumberFormatException ignored) {
                // A name with a line break in it splits into lines that are not entries.
            }
        }
        entries.sort(Comparator.comparing((Entry entry) -> !entry.directory()).thenComparing(Entry::name));
        return entries;
    }

    public void download(String pod, String container, String file, OutputStream out) throws IOException {
        exec.exec(pod, container, List.of("cat", normalize(file)), null, out);
    }

    /** The last {@link #TAIL_BYTES} of a file. */
    public void tail(String pod, String container, String file, OutputStream out) throws IOException {
        exec.exec(pod, container, List.of("tail", "-c", String.valueOf(TAIL_BYTES), normalize(file)), null, out);
    }

    /** A file or folder as a gzipped tar, with the folder at its top. */
    public void archive(String pod, String container, String target, OutputStream out) throws IOException {
        final String path = normalize(target);
        final String parent = path.equals("/") ? "/" : parent(path);
        final String name = path.equals("/") ? "." : "./" + name(path);
        exec.exec(pod, container, List.of("tar", "czf", "-", "-C", parent, name), null, out);
    }

    /** Writes a new file into a folder, refusing to replace one that is there. */
    public void upload(String pod, String container, String folder, String name, InputStream in) throws IOException {
        if (name.isEmpty() || name.equals(".") || name.equals("..") || name.contains("/") || name.contains("\0")) {
            throw new IllegalArgumentException("Not a file name: " + name);
        }
        final String path = normalize(folder + "/" + name);
        // Written beside the target, then linked into place. ln refuses a name that is taken, so the check and the
        // write are one step, and a failed upload never leaves a partial file under the target's name.
        final String staged = normalize(folder + "/." + name + ".upload-" + UUID.randomUUID());
        try {
            exec.exec(pod, container, List.of("dd", "of=" + staged, "bs=65536"), in, OutputStream.nullOutputStream());
            exec.exec(pod, container, List.of("ln", "--", staged, path), null, OutputStream.nullOutputStream());
        } catch (PodExec.ExecException failed) {
            if (exists(pod, container, path)) {
                throw new FileExists(path);
            }
            throw failed;
        } finally {
            try {
                exec.exec(pod, container, List.of("rm", "-f", "--", staged), null, OutputStream.nullOutputStream());
            } catch (PodExec.ExecException leftBehind) {
                LOG.log(System.Logger.Level.WARNING, "Could not remove the staged upload " + staged, leftBehind);
            }
        }
    }

    private boolean exists(String pod, String container, String path) throws IOException {
        try {
            exec.exec(pod, container, List.of("stat", "-c", "%F", path), null, OutputStream.nullOutputStream());
            return true;
        } catch (PodExec.ExecException e) {
            return false;
        }
    }

    /** An absolute path with no {@code .}, {@code ..} or empty parts, since a path from a page can't be trusted. */
    public static String normalize(String path) {
        final Deque<String> parts = new ArrayDeque<>();
        for (String part : path.split("/")) {
            if (part.isEmpty() || part.equals(".")) {
                continue;
            }
            if (part.equals("..")) {
                parts.pollLast();
            } else {
                parts.addLast(part);
            }
        }
        return "/" + String.join("/", parts);
    }

    public static String parent(String path) {
        final String normalized = normalize(path);
        final int slash = normalized.lastIndexOf('/');
        return slash <= 0 ? "/" : normalized.substring(0, slash);
    }

    public static String name(String path) {
        final String normalized = normalize(path);
        return normalized.substring(normalized.lastIndexOf('/') + 1);
    }

    /** A file that is already there. */
    public static final class FileExists extends IOException {
        public FileExists(String path) {
            super(path + " is already there");
        }
    }
}
