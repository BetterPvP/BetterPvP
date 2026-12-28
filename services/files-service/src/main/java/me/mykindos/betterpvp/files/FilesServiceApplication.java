package me.mykindos.betterpvp.files;

import com.sun.net.httpserver.HttpServer;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;

/**
 * The files service: a web page to browse, download and upload files in the running pods of one namespace.
 * <p>
 * It listens on {@code FILES_BIND} (127.0.0.1) and {@code FILES_PORT} (8080). On 127.0.0.1 nothing else in the
 * cluster can reach it, only a port-forward, which takes cluster credentials. {@code FILES_HOSTS} is the names
 * the page can be opened through besides localhost, split by commas. {@code FILES_NAMESPACE} (bpvp) is the namespace, {@code KUBERNETES_URL}, {@code KUBERNETES_TOKEN_FILE} and {@code KUBERNETES_CA_FILE} the API, which
 * default to the pod's own service account.
 */
public final class FilesServiceApplication {

    private static final System.Logger LOG = System.getLogger(FilesServiceApplication.class.getName());
    private static final String ACCOUNT = "/var/run/secrets/kubernetes.io/serviceaccount/";

    private FilesServiceApplication() {
    }

    public static void main(String[] args) throws IOException {
        final Path tokenFile = Path.of(env("KUBERNETES_TOKEN_FILE", ACCOUNT + "token"));
        final KubeApi api = new KubeApi(httpClient(Path.of(env("KUBERNETES_CA_FILE", ACCOUNT + "ca.crt"))),
                env("KUBERNETES_URL", "https://kubernetes.default.svc"), env("FILES_NAMESPACE", "bpvp"),
                () -> readToken(tokenFile));

        final InetSocketAddress address = new InetSocketAddress(env("FILES_BIND", "127.0.0.1"),
                Integer.parseInt(env("FILES_PORT", "8080")));
        final HttpServer server = HttpServer.create(address, 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        new FilesPage(api::pods, new PodFiles(api), Set.copyOf(List.of(env("FILES_HOSTS", "localhost").split(" *, *")))).register(server);
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(1)));
        LOG.log(System.Logger.Level.INFO, "Files service is on " + address);
    }

    private static String readToken(Path tokenFile) {
        try {
            return Files.exists(tokenFile) ? Files.readString(tokenFile) : null;
        } catch (IOException exception) {
            LOG.log(System.Logger.Level.WARNING, "Could not read the Kubernetes token at " + tokenFile, exception);
            return null;
        }
    }

    /** Trusts the cluster's own certificate authority when it is mounted, and the JVM's otherwise. */
    private static HttpClient httpClient(Path ca) throws IOException {
        final HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .executor(Executors.newVirtualThreadPerTaskExecutor());
        if (!Files.exists(ca)) {
            return builder.build();
        }
        try (InputStream in = Files.newInputStream(ca)) {
            final KeyStore trusted = KeyStore.getInstance(KeyStore.getDefaultType());
            trusted.load(null, null);
            int index = 0;
            for (Certificate certificate : CertificateFactory.getInstance("X.509").generateCertificates(in)) {
                trusted.setCertificateEntry("cluster-" + index++, certificate);
            }
            final TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trust.init(trusted);
            final SSLContext ssl = SSLContext.getInstance("TLS");
            ssl.init(null, trust.getTrustManagers(), null);
            return builder.sslContext(ssl).build();
        } catch (GeneralSecurityException exception) {
            throw new IOException("Could not trust the cluster certificate at " + ca, exception);
        }
    }

    private static String env(String name, String fallback) {
        final String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
