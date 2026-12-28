package me.mykindos.betterpvp.files;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The web page: pods, then a folder of one of their containers, with links to download a file, the end of a log or a
 * folder as a tar, and a box to upload into the folder.
 * <p>
 * It answers only requests for {@code localhost}, {@code 127.0.0.1} or a name it was given, so a web page that points its
 * own name at this address can't read it.
 */
public final class FilesPage {

    private static final System.Logger LOG = System.getLogger(FilesPage.class.getName());

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'")
            .withZone(ZoneOffset.UTC);
    private static final String STYLE = "body{font:14px system-ui,sans-serif;margin:24px;color:#222}"
            + "table{border-collapse:collapse}td,th{padding:3px 14px 3px 0;text-align:left}"
            + "td.n{text-align:right}a{color:#0b5cad;text-decoration:none}a:hover{text-decoration:underline}"
            + ".err{color:#b00}.dim{color:#888}";

    private final Pods pods;
    private final PodFiles files;
    private final Set<String> hosts;

    /** @param hosts the names it can be opened through besides localhost, without a port */
    public FilesPage(@NotNull Pods pods, @NotNull PodFiles files, @NotNull Set<String> hosts) {
        this.pods = pods;
        this.files = files;
        this.hosts = hosts;
    }

    public void register(@NotNull HttpServer server) {
        server.createContext("/", this::handle);
    }

    /** The pods to offer. */
    @FunctionalInterface
    public interface Pods {
        List<KubeApi.Pod> list() throws IOException;
    }

    void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            final String host = exchange.getRequestHeaders().getFirst("Host");
            if (host == null || !isOpenThrough(host.replaceFirst(":\\d+$", ""))) {
                send(exchange, 403, "text/plain", "Open this page through localhost.");
                return;
            }
            final Map<String, String> query = query(exchange.getRequestURI());
            final String pod = query.getOrDefault("pod", "");
            final String container = query.getOrDefault("c", "");
            final String path = PodFiles.normalize(query.getOrDefault("path", "/"));
            try {
                switch (exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath()) {
                    case "GET /" -> send(exchange, 200, "text/html", pods());
                    case "GET /browse" -> send(exchange, 200, "text/html", folder(pod, container, path));
                    case "GET /file" -> files.download(pod, container, path, new Response(exchange,
                            "application/octet-stream", attachment(PodFiles.name(path))));
                    case "GET /tail" -> files.tail(pod, container, path, new Response(exchange,
                            "text/plain; charset=utf-8", "inline"));
                    case "GET /archive" -> files.archive(pod, container, path, new Response(exchange,
                            "application/gzip", attachment(archiveName(path))));
                    case "PUT /upload" -> {
                        files.upload(pod, container, path, query.getOrDefault("name", ""), exchange.getRequestBody());
                        send(exchange, 201, "text/plain", "Uploaded");
                    }
                    default -> send(exchange, 404, "text/plain", "Not found");
                }
            } catch (PodFiles.FileExists e) {
                send(exchange, 409, "text/plain", e.getMessage());
            } catch (IllegalArgumentException e) {
                send(exchange, 400, "text/plain", e.getMessage());
            } catch (IOException | RuntimeException e) {
                final String reason = e.getMessage() == null ? e.toString() : e.getMessage();
                LOG.log(System.Logger.Level.WARNING, exchange.getRequestURI() + " failed: " + reason);
                if (exchange.getResponseCode() == -1) {
                    send(exchange, 502, "text/html", page("Failed", "<p class=err>" + escape(reason) + "</p>"));
                }
            }
        }
    }

    private boolean isOpenThrough(String host) {
        return host.equals("localhost") || host.equals("127.0.0.1") || hosts.contains(host);
    }

    private String pods() throws IOException {
        final StringBuilder rows = new StringBuilder();
        for (KubeApi.Pod pod : pods.list()) {
            rows.append("<tr><td>").append(escape(pod.name())).append("</td><td>")
                    .append(pod.server() == null ? "" : escape(pod.server())).append("</td><td class=dim>")
                    .append(escape(pod.phase())).append("</td><td>");
            for (String container : pod.containers()) {
                rows.append(link("/browse", pod.name(), container, "/", container)).append(' ');
            }
            rows.append("</td></tr>");
        }
        return page("Pods", "<table><tr><th>Pod</th><th>Server</th><th>Phase</th><th>Containers</th></tr>" + rows
                + "</table>");
    }

    private String folder(String pod, String container, String path) throws IOException {
        final List<PodFiles.Entry> entries = files.list(pod, container, path);
        final StringBuilder crumbs = new StringBuilder("<a href=\"/\">pods</a> / ")
                .append(link("/browse", pod, container, "/", pod + ":" + container));
        String walked = "";
        for (String part : path.substring(1).split("/")) {
            if (!part.isEmpty()) {
                walked += "/" + part;
                crumbs.append(" / ").append(link("/browse", pod, container, walked, part));
            }
        }

        final StringBuilder rows = new StringBuilder();
        if (!path.equals("/")) {
            rows.append("<tr><td>").append(link("/browse", pod, container, PodFiles.parent(path), "..")).append("</td></tr>");
        }
        for (PodFiles.Entry entry : entries) {
            final String child = (path.equals("/") ? "" : path) + "/" + entry.name();
            rows.append("<tr><td>").append(entry.directory()
                            ? link("/browse", pod, container, child, entry.name() + "/")
                            : link("/file", pod, container, child, entry.name()))
                    .append(entry.link() ? " <span class=dim>link</span>" : "")
                    .append("</td><td class=n>").append(entry.directory() ? "" : size(entry.size()))
                    .append("</td><td class=dim>").append(TIME.format(Instant.ofEpochSecond(entry.modifiedSeconds())))
                    .append("</td><td>").append(entry.directory()
                            ? link("/archive", pod, container, child, ".tar.gz")
                            : link("/tail", pod, container, child, "tail"))
                    .append("</td></tr>");
        }
        final String upload = "<p>" + link("/archive", pod, container, path, "Download this folder")
                + " &middot; Upload here: <input type=file id=f> <span id=s></span></p><script>"
                + "f.onchange=async()=>{const x=f.files[0];if(!x)return;s.textContent='Uploading...';"
                + "const r=await fetch('/upload'+location.search+'&name='+encodeURIComponent(x.name),"
                + "{method:'PUT',body:x});s.textContent=r.ok?'':await r.text();if(r.ok)location.reload()}</script>";
        return page(pod + ":" + path, "<p>" + crumbs + "</p>" + upload + "<table>" + rows + "</table>");
    }

    private static String link(String route, String pod, String container, String path, String text) {
        return "<a href=\"" + route + "?pod=" + encode(pod) + "&c=" + encode(container) + "&path=" + encode(path)
                + "\">" + escape(text) + "</a>";
    }

    private static String attachment(String name) {
        return "attachment; filename=\"" + name.replaceAll("[\"\\\\\\p{Cntrl}]", "_") + "\"";
    }

    private static String archiveName(String path) {
        return (path.equals("/") ? "root" : PodFiles.name(path)) + ".tar.gz";
    }

    static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        final String[] units = {"KB", "MB", "GB", "TB"};
        double value = bytes;
        int unit = -1;
        while (value >= 1024 && unit < units.length - 1) {
            value /= 1024;
            unit++;
        }
        return String.format("%.1f %s", value, units[unit]);
    }

    private static String page(String title, String body) {
        return "<!doctype html><meta charset=utf-8><title>" + escape(title) + " - files</title><style>" + STYLE
                + "</style>" + body;
    }

    static String escape(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static Map<String, String> query(URI uri) {
        final Map<String, String> query = new HashMap<>();
        final String raw = uri.getRawQuery();
        if (raw != null) {
            for (String pair : raw.split("&")) {
                final int equals = pair.indexOf('=');
                if (equals > 0) {
                    query.put(URLDecoder.decode(pair.substring(0, equals), StandardCharsets.UTF_8),
                            URLDecoder.decode(pair.substring(equals + 1), StandardCharsets.UTF_8));
                }
            }
        }
        return query;
    }

    private static void send(HttpExchange exchange, int status, String type, String body) throws IOException {
        final byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type + (type.contains("charset") ? "" : "; charset=utf-8"));
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    /**
     * The body of a download, which sends its headers with the first bytes, so a command that fails before printing
     * anything still gets an error page.
     */
    private static final class Response extends OutputStream {

        private final HttpExchange exchange;
        private final String type;
        private final String disposition;
        private OutputStream body;

        private Response(HttpExchange exchange, String type, String disposition) {
            this.exchange = exchange;
            this.type = type;
            this.disposition = disposition;
        }

        private OutputStream body() throws IOException {
            if (body == null) {
                exchange.getResponseHeaders().set("Content-Type", type);
                exchange.getResponseHeaders().set("Content-Disposition", disposition);
                exchange.sendResponseHeaders(200, 0);
                body = exchange.getResponseBody();
            }
            return body;
        }

        @Override
        public void write(int b) throws IOException {
            body().write(b);
        }

        @Override
        public void write(byte @NotNull [] bytes, int offset, int length) throws IOException {
            body().write(bytes, offset, length);
        }

        @Override
        public void flush() throws IOException {
            body().flush();
        }
    }
}
