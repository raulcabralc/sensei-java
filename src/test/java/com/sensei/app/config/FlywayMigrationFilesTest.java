package com.sensei.app.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Arquivos de migração em classpath:db/migration, sem banco de dados.
 */
class FlywayMigrationFilesTest {
    private static final Pattern FILE_NAME = Pattern.compile("^V(\\d+)__([a-z0-9]+(?:_[a-z0-9]+)*)\\.json$");
    private static final ObjectMapper JSON = new ObjectMapper();

    /**
     * SHA-256 das migrações já validadas. Migrações aplicadas NUNCA devem ser editadas: o Flyway
     * registra o checksum no histórico e a validação falharia em todos os bancos já migrados.
     * Para mudar o banco, crie uma nova versão (V5__..., V6__...).
     */
    private static final Map<String, String> APPLIED_MIGRATION_SHA256 = Map.of(
            "V1__users_email_unique_index.json", "b05333a28060c120f090e1f7bb5d33c2b7f55afd10dc550aa4cb3e0e02862562",
            "V2__classes_teacher_id_index.json", "cfc17e4bae88601acd4f4016ab7e3fd5473740c835503329059799bc2ab51ba8",
            "V3__classes_student_ids_index.json", "f866408ecbeae9bd2f89e83e502329a653402ab32dc24d9c1d7e6c5f23e77b5a",
            "V4__materials_class_id_status_index.json", "f5f028e4d14ab594d6b92c838ad5863567adf976bc555c382aed02b08c0f9ad1"
    );

    private static final Map<String, Resource> migrations = new LinkedHashMap<>();

    @BeforeAll
    static void loadMigrations() throws Exception {
        Resource[] resources = new PathMatchingResourcePatternResolver().getResources("classpath:db/migration/*");
        Arrays.stream(resources)
                .sorted((a, b) -> Integer.compare(version(a.getFilename()), version(b.getFilename())))
                .forEach(resource -> migrations.put(resource.getFilename(), resource));
    }

    private static int version(String fileName) {
        Matcher matcher = FILE_NAME.matcher(fileName);
        return matcher.matches() ? Integer.parseInt(matcher.group(1)) : Integer.MAX_VALUE;
    }

    private static JsonNode read(String fileName) throws Exception {
        try (InputStream in = migrations.get(fileName).getInputStream()) {
            return JSON.readTree(in);
        }
    }

    @Test
    void onlyVersionedJsonMigrationsWithSequentialVersions() {
        assertThat(migrations.keySet()).allMatch(name -> FILE_NAME.matcher(name).matches(),
                "Vn__descricao_em_snake_case.json (sem .js: tipos de migração não podem ser misturados)");

        List<Integer> versions = migrations.keySet().stream().map(FlywayMigrationFilesTest::version).toList();
        List<Integer> expected = new ArrayList<>();
        for (int v = 1; v <= versions.size(); v++) {
            expected.add(v);
        }
        assertThat(versions).isEqualTo(expected);
    }

    @Test
    void theFourPlannedMigrationsExist() {
        assertThat(migrations.keySet()).containsExactly(
                "V1__users_email_unique_index.json",
                "V2__classes_teacher_id_index.json",
                "V3__classes_student_ids_index.json",
                "V4__materials_class_id_status_index.json");
    }

    @Test
    void eachFileIsExactlyOneNonDestructiveCreateIndexesCommand() throws Exception {
        for (String fileName : migrations.keySet()) {
            JsonNode command = read(fileName);

            assertThat(command.isObject()).as(fileName + ": um único comando (objeto), não um array").isTrue();
            List<String> keys = new ArrayList<>();
            command.fieldNames().forEachRemaining(keys::add);
            assertThat(keys).as(fileName).containsExactly("createIndexes", "indexes");
            assertThat(command.get("indexes").isArray()).as(fileName).isTrue();

            for (JsonNode index : command.get("indexes")) {
                assertThat(index.hasNonNull("name")).as(fileName + ": nome de índice explícito").isTrue();
                assertThat(index.get("key").isObject()).as(fileName).isTrue();
                Set<String> allowedOptions = Set.of("key", "name", "unique");
                index.fieldNames().forEachRemaining(option ->
                        assertThat(allowedOptions).as(fileName + " opção " + option).contains(option));
            }
        }
    }

    @Test
    void migrationsCreateTheExpectedIndexes() throws Exception {
        assertIndex("V1__users_email_unique_index.json", "users", "ux_users_email", "{\"email\":1}", true);
        assertIndex("V2__classes_teacher_id_index.json", "classes", "ix_classes_teacher_id", "{\"teacherId\":1}", false);
        assertIndex("V3__classes_student_ids_index.json", "classes", "ix_classes_student_ids", "{\"studentIds\":1}", false);
        // Ordem classId → status: findByClassId usa o prefixo; findByClassIdAndStatus usa ambos.
        assertIndex("V4__materials_class_id_status_index.json", "materials", "ix_materials_class_id_status",
                "{\"classId\":1,\"status\":1}", false);
    }

    private static void assertIndex(String fileName, String collection, String name, String key, boolean unique)
            throws Exception {
        JsonNode command = read(fileName);
        JsonNode index = command.get("indexes").get(0);

        assertThat(command.get("createIndexes").asText()).isEqualTo(collection);
        assertThat(command.get("indexes")).hasSize(1);
        assertThat(index.get("name").asText()).isEqualTo(name);
        assertThat(JSON.writeValueAsString(index.get("key"))).isEqualTo(key);
        assertThat(index.path("unique").asBoolean(false)).isEqualTo(unique);
    }

    @Test
    void appliedMigrationsAreNeverEdited() throws Exception {
        for (Map.Entry<String, String> expected : APPLIED_MIGRATION_SHA256.entrySet()) {
            byte[] content;
            try (InputStream in = migrations.get(expected.getKey()).getInputStream()) {
                content = in.readAllBytes();
            }
            String sha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));

            assertThat(sha256)
                    .as(expected.getKey() + " foi alterado. Migrações aplicadas não podem ser editadas; crie uma nova versão.")
                    .isEqualTo(expected.getValue());
        }
        assertThat(StreamSupport.stream(migrations.keySet().spliterator(), false).count())
                .isGreaterThanOrEqualTo(APPLIED_MIGRATION_SHA256.size());
    }
}
