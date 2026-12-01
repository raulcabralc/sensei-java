package com.sensei.app.flyway;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import com.sensei.app.SenseiApplication;
import com.sensei.app.config.FlywayMongoConfig.FlywayMongoMigrator;
import com.sensei.app.model.User;
import com.sensei.app.repository.UserRepository;
import org.bson.Document;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.dao.DuplicateKeyException;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integração real do Flyway com MongoDB, no ciclo de vida da aplicação Sensei (SpringApplication).
 *
 * Executa somente com um mongod descartável criado pelo próprio teste:
 * <pre>./mvnw verify -Dsensei.it.mongod=/caminho/para/mongod</pre>
 * Sem a propriedade, os testes são ignorados (a suíte normal não exige MongoDB).
 */
@Tag("integration")
@EnabledIfSystemProperty(named = "sensei.it.mongod", matches = ".+")
class FlywayMongoIntegrationTest {
    private static final String JWT_SECRET = "test-only-jwt-secret-for-automated-tests-0123456789";
    private static final List<String> MIGRATION_SCRIPTS = List.of(
            "V1__users_email_unique_index.json",
            "V2__classes_teacher_id_index.json",
            "V3__classes_student_ids_index.json",
            "V4__materials_class_id_status_index.json");

    private static Path mongodExecutable;
    private static DisposableMongod mongod;
    private static MongoClient client;

    @BeforeAll
    static void startDisposableMongod() throws Exception {
        mongodExecutable = Path.of(System.getProperty("sensei.it.mongod"));
        mongod = DisposableMongod.start(mongodExecutable, false, false);
        client = mongod.client();
    }

    @AfterAll
    static void stopDisposableMongod() throws Exception {
        if (client != null) {
            client.close();
        }
        if (mongod != null) {
            mongod.close();
        }
    }

    // ---------- helpers ----------

    /** Exclui classes @TestConfiguration do component scan (papel do bootstrap do Spring Boot Test). */
    static final class ExcludeTestConfigurations extends TypeExcludeFilter {
        @Override
        public boolean match(MetadataReader reader, MetadataReaderFactory factory) {
            return reader.getAnnotationMetadata().hasAnnotation(TestConfiguration.class.getName());
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof ExcludeTestConfigurations;
        }

        @Override
        public int hashCode() {
            return ExcludeTestConfigurations.class.hashCode();
        }
    }

    private static ConfigurableApplicationContext startApplication(String mongoUri, boolean baseline, int serverPort) {
        return new SpringApplicationBuilder(SenseiApplication.class)
                .initializers(context -> context.getBeanFactory()
                        .registerSingleton("excludeTestConfigurations", new ExcludeTestConfigurations()))
                .registerShutdownHook(false)
                .run("--spring.profiles.active=dev",
                        "--server.port=" + serverPort,
                        "--app.flyway.enabled=true",
                        "--app.flyway.baseline-on-migrate=" + baseline,
                        "--spring.data.mongodb.uri=" + mongoUri,
                        "--app.jwtSecret=" + JWT_SECRET);
    }

    private static String startupFailure(String mongoUri, boolean baseline, int serverPort) {
        Throwable failure = null;
        try {
            startApplication(mongoUri, baseline, serverPort).close();
        } catch (Throwable t) {
            failure = t;
        }
        assertThat(failure).as("a inicialização deveria falhar").isNotNull();
        StringWriter trace = new StringWriter();
        failure.printStackTrace(new PrintWriter(trace));
        return trace.toString();
    }

    private static String newDatabase(String prefix) {
        return "sensei_it_" + prefix + "_" + System.nanoTime();
    }

    private static MongoDatabase db(String name) {
        return client.getDatabase(name);
    }

    private static List<Document> history(String database) {
        return db(database).getCollection("flyway_schema_history").find().into(new ArrayList<>());
    }

    private static List<Document> appliedMigrations(String database) {
        return history(database).stream().filter(doc -> "SQL".equals(doc.getString("type"))).toList();
    }

    private static Map<String, Document> indexes(String database, String collection) {
        return db(database).getCollection(collection).listIndexes().into(new ArrayList<>()).stream()
                .collect(Collectors.toMap(ix -> ix.getString("name"), ix -> ix));
    }

    private static boolean isListening(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 500);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static int register(int port, String email) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Ana\",\"email\":\"" + email
                        + "\",\"role\":\"TEACHER\",\"password\":\"senhaSegura123\"}"))
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    private static void assertAllIndexesCreated(String database) {
        Document email = indexes(database, "users").get("ux_users_email");
        assertThat(email).isNotNull();
        assertThat(email.getBoolean("unique")).isTrue();
        assertThat(email.get("key", Document.class)).isEqualTo(new Document("email", 1));

        assertThat(indexes(database, "classes").get("ix_classes_teacher_id").get("key", Document.class))
                .isEqualTo(new Document("teacherId", 1));
        assertThat(indexes(database, "classes").get("ix_classes_student_ids").get("key", Document.class))
                .isEqualTo(new Document("studentIds", 1));
        assertThat(new ArrayList<>(indexes(database, "materials").get("ix_materials_class_id_status")
                .get("key", Document.class).keySet())).containsExactly("classId", "status");
    }

    // ---------- cenários ----------

    @Test
    void emptyDatabase_isMigratedOnStartup_andASecondStartDoesNotReapply() throws Exception {
        String database = newDatabase("empty");

        try (ConfigurableApplicationContext app = startApplication(mongod.uri(database), false, 0)) {
            assertThat(app.getBean(FlywayMongoMigrator.class).getResult().migrationsExecuted).isEqualTo(4);

            List<Document> applied = appliedMigrations(database);
            assertThat(applied).extracting(doc -> doc.getString("script")).containsExactlyElementsOf(MIGRATION_SCRIPTS);
            assertThat(applied).extracting(doc -> doc.getString("version")).containsExactly("1", "2", "3", "4");
            assertThat(applied).allMatch(doc -> Boolean.TRUE.equals(doc.getBoolean("success")) && doc.get("checksum") != null);
            assertAllIndexesCreated(database);

            // Índice multikey: a consulta por elemento do array studentIds usa ix_classes_student_ids.
            db(database).getCollection("classes").insertOne(new Document("teacherId", "t1").append("studentIds", List.of("s1", "s2")));
            Document plan = db(database).runCommand(new Document("explain",
                    new Document("find", "classes").append("filter", new Document("studentIds", "s2"))));
            assertThat(plan.toJson()).contains("ix_classes_student_ids").contains("\"isMultiKey\": true");

            // O índice único é aplicado pelo banco: o Spring Data lança DuplicateKeyException.
            UserRepository users = app.getBean(UserRepository.class);
            User first = new User();
            first.setEmail("unico@test.com");
            users.save(first);
            User second = new User();
            second.setEmail("unico@test.com");
            assertThatThrownBy(() -> users.save(second)).isInstanceOf(DuplicateKeyException.class);

            // Pela API real: segundo cadastro com o mesmo e-mail responde 409.
            int port = ((ServletWebServerApplicationContext) app).getWebServer().getPort();
            assertThat(register(port, "ana@test.com")).isEqualTo(201);
            assertThat(register(port, "ana@test.com")).isEqualTo(409);
        }

        List<Document> before = appliedMigrations(database);
        try (ConfigurableApplicationContext app = startApplication(mongod.uri(database), false, 0)) {
            assertThat(app.getBean(FlywayMongoMigrator.class).getResult().migrationsExecuted).isZero();
            Flyway flyway = app.getBean(Flyway.class);
            assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
            assertThat(flyway.info().pending()).isEmpty();
        }
        assertThat(appliedMigrations(database)).isEqualTo(before);
    }

    @Test
    void populatedDatabaseWithoutHistory_isRefusedByDefault_andMigratedAfterExplicitBaseline() throws Exception {
        String database = newDatabase("populated");
        db(database).getCollection("users").insertOne(new Document("email", "existente@test.com"));

        String failure = startupFailure(mongod.uri(database), false, 0);
        assertThat(failure).contains("Flyway migration failed").contains("non-empty").contains("baseline");
        assertThat(db(database).getCollection("users").countDocuments()).isEqualTo(1);
        assertThat(db(database).listCollectionNames().into(new ArrayList<>())).doesNotContain("flyway_schema_history");

        // Somente após diagnóstico: baseline explícito na versão 0 (nenhuma migração é pulada).
        try (ConfigurableApplicationContext app = startApplication(mongod.uri(database), true, 0)) {
            assertThat(app.getBean(FlywayMongoMigrator.class).getResult().migrationsExecuted).isEqualTo(4);
        }
        Document baseline = history(database).stream().filter(doc -> "BASELINE".equals(doc.getString("type"))).findFirst().orElseThrow();
        assertThat(baseline.getString("version")).isEqualTo("0");
        assertThat(appliedMigrations(database)).hasSize(4);
        assertAllIndexesCreated(database);
        assertThat(db(database).getCollection("users").countDocuments()).isEqualTo(1);
    }

    @Test
    void duplicateEmails_failMigration_blockStartup_andNothingIsCleanedOrRepaired() throws Exception {
        String database = newDatabase("duplicates");
        db(database).getCollection("users").insertMany(List.of(
                new Document("email", "repetido@test.com").append("name", "A"),
                new Document("email", "repetido@test.com").append("name", "B")));
        int serverPort = DisposableMongod.freePort();

        String failure = startupFailure(mongod.uri(database), true, serverPort);
        assertThat(failure).contains("Flyway migration failed").contains("V1__users_email_unique_index.json")
                .contains("E11000").contains("no data was cleaned or repaired");
        assertThat(isListening(serverPort)).as("o servidor web não pode ter subido").isFalse();

        assertThat(db(database).getCollection("users").countDocuments()).isEqualTo(2);
        assertThat(indexes(database, "users")).doesNotContainKey("ux_users_email");
        assertThat(appliedMigrations(database)).singleElement()
                .satisfies(doc -> {
                    assertThat(doc.getString("version")).isEqualTo("1");
                    assertThat(doc.getBoolean("success")).isFalse();
                });

        // Nova tentativa sem correção manual: continua bloqueada; nada é limpo nem reparado.
        String retry = startupFailure(mongod.uri(database), true, 0);
        assertThat(retry).contains("Flyway migration failed").contains("Validate failed");
        assertThat(db(database).getCollection("users").countDocuments()).isEqualTo(2);
        assertThat(appliedMigrations(database)).singleElement()
                .satisfies(doc -> assertThat(doc.getBoolean("success")).isFalse());
    }

    @Test
    void existingIndexWithTheSameDefinitionIsAccepted() throws Exception {
        String database = newDatabase("same_index");
        db(database).getCollection("users").createIndex(new Document("email", 1),
                new com.mongodb.client.model.IndexOptions().name("ux_users_email").unique(true));

        try (ConfigurableApplicationContext app = startApplication(mongod.uri(database), true, 0)) {
            assertThat(app.getBean(FlywayMongoMigrator.class).getResult().migrationsExecuted).isEqualTo(4);
        }
        assertThat(indexes(database, "users")).containsOnlyKeys("_id_", "ux_users_email");
    }

    @Test
    void indexWithTheSameNameButDifferentDefinitionBlocksStartup_andIsNotDropped() throws Exception {
        String database = newDatabase("conflicting_index");
        // Mesmo nome da V1, mas sem unique: conflito de definição.
        db(database).getCollection("users").createIndex(new Document("email", 1),
                new com.mongodb.client.model.IndexOptions().name("ux_users_email"));

        String failure = startupFailure(mongod.uri(database), true, 0);
        assertThat(failure).contains("Flyway migration failed").contains("V1__users_email_unique_index.json");
        Document existing = indexes(database, "users").get("ux_users_email");
        assertThat(existing).isNotNull();
        assertThat(existing.getBoolean("unique", false)).as("o índice existente não é alterado nem removido").isFalse();
    }

    @Test
    void nonUniqueIndexOnTheSameKeyUnderAnotherName_coexistsWithTheUniqueIndex() throws Exception {
        // Comportamento observado no MongoDB 8.0: chave igual com opções diferentes (unique) e nomes
        // diferentes é aceita. A migração não remove o índice preexistente.
        String database = newDatabase("coexisting_index");
        db(database).getCollection("users").createIndex(new Document("email", 1),
                new com.mongodb.client.model.IndexOptions().name("email_1"));

        try (ConfigurableApplicationContext app = startApplication(mongod.uri(database), true, 0)) {
            assertThat(app.getBean(FlywayMongoMigrator.class).getResult().migrationsExecuted).isEqualTo(4);
        }
        assertThat(indexes(database, "users")).containsKeys("email_1", "ux_users_email");
        assertThat(indexes(database, "users").get("ux_users_email").getBoolean("unique")).isTrue();
    }

    @Test
    void divergentHistory_checksumMismatchBlocksStartup_withoutRepair() throws Exception {
        String database = newDatabase("divergent");
        startApplication(mongod.uri(database), false, 0).close();
        db(database).getCollection("flyway_schema_history").updateOne(
                new Document("version", "2"), new Document("$set", new Document("checksum", 12345)));

        String failure = startupFailure(mongod.uri(database), false, 0);
        assertThat(failure).contains("Flyway migration failed").containsIgnoringCase("checksum");
        assertThat(history(database).stream().filter(doc -> "2".equals(doc.getString("version"))).findFirst().orElseThrow()
                .getInteger("checksum")).isEqualTo(12345);
    }

    @Test
    void replicaSet_migratesWithoutTransactions() throws Exception {
        try (DisposableMongod replicaSet = DisposableMongod.start(mongodExecutable, true, false);
             MongoClient rsClient = replicaSet.client()) {
            String database = newDatabase("replica_set");
            // Coleção já existente: em transação, createIndexes falharia (erro 263).
            rsClient.getDatabase(database).getCollection("users").insertOne(new Document("email", "a@test.com"));

            try (ConfigurableApplicationContext app = startApplication(replicaSet.uri(database), true, 0)) {
                assertThat(app.getBean(FlywayMongoMigrator.class).getResult().migrationsExecuted).isEqualTo(4);
            }
            try (ConfigurableApplicationContext app = startApplication(replicaSet.uri(database), true, 0)) {
                assertThat(app.getBean(FlywayMongoMigrator.class).getResult().migrationsExecuted).isZero();
            }
            assertThat(rsClient.getDatabase(database).getCollection("flyway_schema_history")
                    .countDocuments(new Document("type", "SQL").append("success", true))).isEqualTo(4);
        }
    }

    @Test
    void authenticatedUri_isUsed_andCredentialsNeverAppearInFailures() throws Exception {
        try (DisposableMongod secured = DisposableMongod.start(mongodExecutable, false, true)) {
            String database = newDatabase("auth");

            try (ConfigurableApplicationContext app = startApplication(secured.uri(database), false, 0)) {
                assertThat(app.getBean(FlywayMongoMigrator.class).getResult().migrationsExecuted).isEqualTo(4);
            }

            String wrongPassword = "Wrong-Password-For-Test-987";
            String failure = startupFailure(secured.uri(newDatabase("auth_wrong"), wrongPassword), false, 0);
            assertThat(failure).contains("Flyway migration failed")
                    .doesNotContain(wrongPassword)
                    .doesNotContain(secured.adminPassword());
        }
    }
}
