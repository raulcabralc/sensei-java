package com.sensei.app.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Configuração da integração Flyway + MongoDB, sem banco de dados.
 */
class FlywayMongoConfigTest {
    private static final String URI = "mongodb://sensei:not-a-real-password@127.0.0.1:1/sensei?authSource=admin";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(FlywayMongoConfig.class)
            .withPropertyValues("spring.data.mongodb.uri=" + URI);

    @Test
    void flywayUsesTheApplicationUriAndTheValidatedSettings() throws IOException {
        FlywayMongoConfig config = new FlywayMongoConfig();
        try (FlywayMongoConfig.MigrationsDirectory migrations = config.flywayMigrationsDirectory()) {
            Configuration configuration = config.flyway(migrations, URI, false).getConfiguration();

            assertThat(configuration.getUrl()).isEqualTo(URI);
            assertThat(Arrays.stream(configuration.getLocations()).map(Object::toString))
                    .singleElement().asString().startsWith("filesystem:").contains("sensei-flyway-migrations-");
            assertThat(configuration.getSqlMigrationSuffixes()).containsExactly(".json");
            assertThat(configuration.isExecuteInTransaction()).as("índices não podem ser criados em transação no replica set").isFalse();
            assertThat(configuration.isCleanDisabled()).isTrue();
            assertThat(configuration.isValidateOnMigrate()).isTrue();
            assertThat(configuration.isBaselineOnMigrate()).isFalse();
            assertThat(configuration.getBaselineVersion().getVersion()).isEqualTo("0");
        }
    }

    @Test
    void baselineOnMigrateIsOnlyEnabledExplicitly() throws IOException {
        FlywayMongoConfig config = new FlywayMongoConfig();
        try (FlywayMongoConfig.MigrationsDirectory migrations = config.flywayMigrationsDirectory()) {
            Configuration explicit = config.flyway(migrations, URI, true).getConfiguration();

            assertThat(explicit.isBaselineOnMigrate()).isTrue();
            // Versão 0: o baseline não marca nenhuma migração real como aplicada.
            assertThat(explicit.getBaselineVersion().getVersion()).isEqualTo("0");
        }
    }

    @Test
    void migrationsAreCopiedByteForByte_andTheTemporaryDirectoryIsRemovedOnClose() throws IOException {
        FlywayMongoConfig.MigrationsDirectory migrations = new FlywayMongoConfig().flywayMigrationsDirectory();
        Path directory = migrations.directory();

        Resource[] originals = new PathMatchingResourcePatternResolver().getResources("classpath:db/migration/*.json");
        assertThat(originals).hasSize(4);
        try (Stream<Path> copies = Files.list(directory)) {
            assertThat(copies.map(p -> p.getFileName().toString()))
                    .containsExactlyInAnyOrder(Arrays.stream(originals).map(Resource::getFilename).toArray(String[]::new));
        }
        for (Resource original : originals) {
            try (InputStream in = original.getInputStream()) {
                // Mesmo conteúdo: o checksum registrado pelo Flyway não muda.
                assertThat(Files.readAllBytes(directory.resolve(original.getFilename()))).isEqualTo(in.readAllBytes());
            }
        }

        migrations.close();
        assertThat(directory).doesNotExist();
    }

    @Test
    void migrationsCanBeExtractedFromInsideAJar() throws IOException {
        Path jar = Files.createTempFile("sensei-migrations-", ".jar");
        byte[] content = "{\"createIndexes\":\"x\",\"indexes\":[{\"key\":{\"a\":1},\"name\":\"ix_x_a\"}]}".getBytes();
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            // Como nos JARs gerados pelo Maven/Spring Boot, com entradas de diretório.
            out.putNextEntry(new JarEntry("db/"));
            out.closeEntry();
            out.putNextEntry(new JarEntry("db/migration/"));
            out.closeEntry();
            out.putNextEntry(new JarEntry("db/migration/V1__inside_jar.json"));
            out.write(content);
            out.closeEntry();
        }

        try (URLClassLoader classLoader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, null);
             FlywayMongoConfig.MigrationsDirectory migrations =
                     FlywayMongoConfig.MigrationsDirectory.extract(new PathMatchingResourcePatternResolver(classLoader))) {
            assertThat(Files.readAllBytes(migrations.directory().resolve("V1__inside_jar.json"))).isEqualTo(content);
        } finally {
            Files.deleteIfExists(jar);
        }
    }

    @Test
    void integrationIsDisabledWhenPropertyIsFalseOrAbsent() {
        contextRunner.withPropertyValues("app.flyway.enabled=false").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(Flyway.class);
            assertThat(context).doesNotHaveBean(FlywayMongoConfig.FlywayMongoMigrator.class);
        });

        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(Flyway.class);
        });
    }

    @Test
    void failedMigrationStopsStartupWithoutLeakingCredentials() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            closedPort = socket.getLocalPort();
        }
        String password = "Top-Secret-Pw-123";
        String unreachable = "mongodb://sensei:" + password + "@127.0.0.1:" + closedPort
                + "/sensei?authSource=admin&serverSelectionTimeoutMS=500&connectTimeoutMS=500";

        new ApplicationContextRunner()
                .withUserConfiguration(FlywayMongoConfig.class)
                .withPropertyValues("app.flyway.enabled=true", "spring.data.mongodb.uri=" + unreachable)
                .run(context -> {
                    assertThat(context).hasFailed();
                    StringWriter trace = new StringWriter();
                    context.getStartupFailure().printStackTrace(new PrintWriter(trace));

                    assertThat(trace.toString())
                            .contains("Flyway migration failed")
                            .contains("Versionamento do banco com Flyway")
                            .doesNotContain(password);
                });
    }

    @Test
    void sanitizeRemovesCredentialsFromUrisAndAssignments() {
        assertThat(FlywayMongoConfig.sanitize("failed for mongodb://user:pw@127.0.0.1:27017/sensei"))
                .isEqualTo("failed for mongodb://***@127.0.0.1:27017/sensei");
        assertThat(FlywayMongoConfig.sanitize("mongodb+srv://user:pw@cluster0.example.net/db"))
                .isEqualTo("mongodb+srv://***@cluster0.example.net/db");
        assertThat(FlywayMongoConfig.sanitize("password=abc123 other")).isEqualTo("password=*** other");
        assertThat(FlywayMongoConfig.sanitize("no credentials here")).isEqualTo("no credentials here");
    }
}
