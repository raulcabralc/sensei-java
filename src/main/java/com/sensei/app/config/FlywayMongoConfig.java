package com.sensei.app.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.output.MigrateResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Versionamento do MongoDB com Flyway (Native Connector, migrações JSON).
 *
 * <ul>
 *   <li>Usa a mesma URI da aplicação (spring.data.mongodb.uri), com credenciais e authSource.</li>
 *   <li>Migrações em classpath:db/migration, sufixo .json, um comando MongoDB por arquivo.
 *       Na inicialização são copiadas para um diretório temporário (ver {@link MigrationsDirectory}).</li>
 *   <li>Sem transação: em replica set, o MongoDB não permite criar índices em coleções existentes
 *       dentro de transações (erro 263, comprovado no Lote 04A).</li>
 *   <li>clean desabilitado; baseline somente com app.flyway.baseline-on-migrate=true (versão 0,
 *       que não pula nenhuma migração).</li>
 *   <li>As migrações rodam durante a inicialização do contexto, antes de o servidor web aceitar
 *       requisições. Uma falha interrompe a inicialização.</li>
 * </ul>
 *
 * A autoconfiguração JDBC do Spring Boot fica desligada (spring.flyway.enabled=false);
 * esta integração é controlada por app.flyway.enabled.
 */
@Configuration
@ConditionalOnProperty(prefix = "app.flyway", name = "enabled", havingValue = "true")
public class FlywayMongoConfig {
    static final String MIGRATIONS_LOCATION = "classpath:db/migration";
    static final String MIGRATION_SUFFIX = ".json";
    static final String BASELINE_VERSION = "0";

    /**
     * Cópia das migrações do classpath para um diretório temporário exclusivo.
     * O Native Connector do Flyway 12.0.2 encontra as migrações dentro do JAR do Spring Boot,
     * mas as lê como arquivos do sistema de arquivos: em java -jar, a leitura falha
     * ("Failed to execute script V1__...json"). O conteúdo copiado é idêntico (mesmo checksum).
     */
    @Bean(destroyMethod = "close")
    public MigrationsDirectory flywayMigrationsDirectory() throws IOException {
        return MigrationsDirectory.extract(new PathMatchingResourcePatternResolver(FlywayMongoConfig.class.getClassLoader()));
    }

    @Bean
    public Flyway flyway(
            MigrationsDirectory migrationsDirectory,
            @Value("${spring.data.mongodb.uri}") String mongoUri,
            @Value("${app.flyway.baseline-on-migrate:false}") boolean baselineOnMigrate
    ) {
        return Flyway.configure()
                .dataSource(mongoUri, null, null)
                .locations(migrationsDirectory.flywayLocation())
                .sqlMigrationSuffixes(MIGRATION_SUFFIX)
                .executeInTransaction(false)
                .cleanDisabled(true)
                .baselineOnMigrate(baselineOnMigrate)
                .baselineVersion(BASELINE_VERSION)
                .validateOnMigrate(true)
                .load();
    }

    @Bean
    public FlywayMongoMigrator flywayMongoMigrator(Flyway flyway) {
        return new FlywayMongoMigrator(flyway);
    }

    /**
     * Executa as migrações pendentes na inicialização. Não executa clean, repair nem baseline
     * por conta própria (baseline só ocorre se explicitamente habilitado na configuração).
     */
    public static class FlywayMongoMigrator implements InitializingBean {
        private static final Logger log = LoggerFactory.getLogger(FlywayMongoMigrator.class);

        private final Flyway flyway;
        private MigrateResult result;

        FlywayMongoMigrator(Flyway flyway) {
            this.flyway = flyway;
        }

        @Override
        public void afterPropertiesSet() {
            try {
                result = flyway.migrate();
                log.info("Flyway: {} migration(s) applied to database \"{}\"; current version: {}",
                        result.migrationsExecuted, result.database,
                        result.targetSchemaVersion != null ? result.targetSchemaVersion : result.initialSchemaVersion);
            } catch (FlywayException e) {
                throw new IllegalStateException("Flyway migration failed: " + describe(e)
                        + " The application was not started and no data was cleaned or repaired."
                        + " See README section \"Versionamento do banco com Flyway\".");
            }
        }

        public MigrateResult getResult() {
            return result;
        }
    }

    /**
     * Diretório temporário com as migrações JSON copiadas de classpath:db/migration.
     * Removido ao encerrar o contexto.
     */
    public static final class MigrationsDirectory implements AutoCloseable {
        private static final Logger log = LoggerFactory.getLogger(MigrationsDirectory.class);

        private final Path directory;

        private MigrationsDirectory(Path directory) {
            this.directory = directory;
        }

        static MigrationsDirectory extract(ResourcePatternResolver resolver) throws IOException {
            Resource[] resources = resolver.getResources(MIGRATIONS_LOCATION + "/*" + MIGRATION_SUFFIX);
            if (resources.length == 0) {
                throw new IllegalStateException("No Flyway migrations found in " + MIGRATIONS_LOCATION);
            }

            Path directory = Files.createTempDirectory("sensei-flyway-migrations-");
            MigrationsDirectory migrations = new MigrationsDirectory(directory);
            try {
                for (Resource resource : resources) {
                    String fileName = resource.getFilename();
                    if (fileName == null || fileName.contains("/") || fileName.contains("\\")) {
                        throw new IllegalStateException("Invalid migration file name: " + fileName);
                    }
                    try (InputStream in = resource.getInputStream()) {
                        Files.copy(in, directory.resolve(fileName));
                    }
                }
            } catch (IOException | RuntimeException e) {
                migrations.close();
                throw e;
            }
            log.debug("Flyway: {} migration file(s) prepared in {}", resources.length, directory);
            return migrations;
        }

        Path directory() {
            return directory;
        }

        String flywayLocation() {
            return "filesystem:" + directory.toAbsolutePath().toString().replace('\\', '/');
        }

        @Override
        public void close() {
            try (Stream<Path> paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            } catch (IOException e) {
                log.warn("Could not delete temporary Flyway migrations directory {}", directory);
            }
        }
    }

    private static final Pattern URI_CREDENTIALS =Pattern.compile("(mongodb(?:\\+srv)?://)[^@/\\s]+@");
    private static final Pattern PASSWORD_ASSIGNMENT = Pattern.compile("(?i)(password\\s*[=:]\\s*)\\S+");

    /**
     * Mensagem da falha e de suas causas, sem credenciais. A exceção original não é encadeada
     * para que a URI (que pode conter usuário e senha) não apareça em stack traces.
     */
    static String describe(Throwable failure) {
        StringBuilder message = new StringBuilder();
        Throwable current = failure;
        for (int depth = 0; current != null && depth < 5; depth++, current = current.getCause()) {
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                if (!message.isEmpty()) {
                    message.append(" | caused by: ");
                }
                message.append(current.getMessage().strip());
            }
        }
        return sanitize(message.toString());
    }

    static String sanitize(String text) {
        String withoutUriCredentials = URI_CREDENTIALS.matcher(text).replaceAll("$1***@");
        return PASSWORD_ASSIGNMENT.matcher(withoutUriCredentials).replaceAll("$1***");
    }
}
