package com.sensei.app.flyway;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.bson.Document;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * mongod temporário e exclusivo para testes de integração.
 *
 * <ul>
 *   <li>Escuta somente em 127.0.0.1, numa porta livre (nunca 27017).</li>
 *   <li>Usa um diretório de dados novo, criado em java.io.tmpdir por esta classe.</li>
 *   <li>{@link #close()} encerra o processo e apaga apenas esse diretório.</li>
 * </ul>
 * Nunca se conecta a instâncias existentes.
 */
final class DisposableMongod implements AutoCloseable {
    private static final String DATA_DIR_PREFIX = "sensei-it-mongod-";
    private static final String ADMIN_USER = "senseiItAdmin";

    private final Process process;
    private final Path dataDir;
    private final int port;
    private final boolean replicaSet;
    private final String adminPassword;

    private DisposableMongod(Process process, Path dataDir, int port, boolean replicaSet, String adminPassword) {
        this.process = process;
        this.dataDir = dataDir;
        this.port = port;
        this.replicaSet = replicaSet;
        this.adminPassword = adminPassword;
    }

    static DisposableMongod start(Path mongodExecutable, boolean replicaSet, boolean auth) throws Exception {
        if (!Files.isRegularFile(mongodExecutable)) {
            throw new IllegalArgumentException("mongod executable not found: " + mongodExecutable);
        }
        int port = freePort();
        Path dataDir = Files.createTempDirectory(DATA_DIR_PREFIX);

        List<String> command = new ArrayList<>(List.of(mongodExecutable.toString(),
                "--port", String.valueOf(port), "--bind_ip", "127.0.0.1",
                "--dbpath", dataDir.toString(), "--logpath", dataDir.resolve("mongod.log").toString()));
        if (replicaSet) {
            command.addAll(List.of("--replSet", "rs0"));
        }
        if (auth) {
            command.add("--auth");
        }

        // O mongod registra em --logpath; a saída padrão é descartada para não manter arquivos travados.
        Process process = new ProcessBuilder(command).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        String password = auth ? randomPassword() : null;
        DisposableMongod mongod = new DisposableMongod(process, dataDir, port, replicaSet, password);

        try {
            mongod.awaitReady();
            if (replicaSet) {
                mongod.initiateReplicaSet();
            }
            if (auth) {
                mongod.createAdminUser();
            }
        } catch (Exception e) {
            mongod.close();
            throw e;
        }
        return mongod;
    }

    private static String randomPassword() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            int port = socket.getLocalPort();
            if (port == 27017) {
                throw new IllegalStateException("Refusing to use the default MongoDB port");
            }
            return port;
        }
    }

    private String directUri() {
        return "mongodb://127.0.0.1:" + port + "/?directConnection=true&serverSelectionTimeoutMS=2000";
    }

    private void awaitReady() throws Exception {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(60));
        while (Instant.now().isBefore(deadline)) {
            if (!process.isAlive()) {
                throw new IllegalStateException("mongod exited with code " + process.exitValue() + "; see " + dataDir);
            }
            try (MongoClient client = MongoClients.create(directUri())) {
                client.getDatabase("admin").runCommand(new Document("hello", 1));
                return;
            } catch (Exception notReadyYet) {
                Thread.sleep(250);
            }
        }
        throw new IllegalStateException("mongod did not start within 60s");
    }

    private void initiateReplicaSet() throws Exception {
        try (MongoClient client = MongoClients.create(directUri())) {
            client.getDatabase("admin").runCommand(new Document("replSetInitiate", new Document("_id", "rs0")
                    .append("members", List.of(new Document("_id", 0).append("host", "127.0.0.1:" + port)))));
            Instant deadline = Instant.now().plus(Duration.ofSeconds(60));
            while (Instant.now().isBefore(deadline)) {
                Document hello = client.getDatabase("admin").runCommand(new Document("hello", 1));
                if (Boolean.TRUE.equals(hello.getBoolean("isWritablePrimary"))) {
                    return;
                }
                Thread.sleep(250);
            }
        }
        throw new IllegalStateException("replica set did not elect a primary within 60s");
    }

    /** Usa a exceção de localhost do MongoDB: o primeiro usuário pode ser criado sem autenticação. */
    private void createAdminUser() {
        try (MongoClient client = MongoClients.create(directUri())) {
            client.getDatabase("admin").runCommand(new Document("createUser", ADMIN_USER)
                    .append("pwd", adminPassword)
                    .append("roles", List.of("root")));
        }
    }

    /** URI de um banco deste mongod, no formato usado pela aplicação (spring.data.mongodb.uri). */
    String uri(String database) {
        return uri(database, adminPassword);
    }

    /** Permite testar credenciais inválidas sem alterar o usuário criado. */
    String uri(String database, String password) {
        StringBuilder uri = new StringBuilder("mongodb://");
        if (adminPassword != null) {
            uri.append(ADMIN_USER).append(':').append(password).append('@');
        }
        uri.append("127.0.0.1:").append(port).append('/').append(database);
        List<String> options = new ArrayList<>();
        if (adminPassword != null) {
            options.add("authSource=admin");
        }
        if (replicaSet) {
            options.add("directConnection=true");
        }
        options.add("serverSelectionTimeoutMS=5000");
        uri.append('?').append(String.join("&", options));
        return uri.toString();
    }

    String adminPassword() {
        return adminPassword;
    }

    MongoClient client() {
        return MongoClients.create(uri("admin"));
    }

    @Override
    public void close() throws Exception {
        process.destroy();
        if (!process.waitFor(15, TimeUnit.SECONDS)) {
            process.destroyForcibly().waitFor(15, TimeUnit.SECONDS);
        }
        deleteOwnDataDir();
    }

    private void deleteOwnDataDir() throws IOException {
        Path tmp = Path.of(System.getProperty("java.io.tmpdir")).toRealPath();
        Path dir = dataDir.toRealPath();
        if (!dir.startsWith(tmp) || !dir.getFileName().toString().startsWith(DATA_DIR_PREFIX)) {
            throw new IllegalStateException("Refusing to delete a directory not created by this test: " + dir);
        }
        // No Windows, os arquivos podem continuar travados por instantes após o fim do processo.
        IOException lastFailure = null;
        for (int attempt = 0; attempt < 20; attempt++) {
            try (Stream<Path> paths = Files.walk(dir)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
                return;
            } catch (IOException e) {
                lastFailure = e;
                try {
                    Thread.sleep(250);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        throw lastFailure;
    }
}
