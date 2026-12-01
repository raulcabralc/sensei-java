package com.sensei.app.docs;

import com.jayway.jsonpath.JsonPath;
import com.sensei.app.dtos.ApiErrorResponse;
import com.sensei.app.enums.UserRole;
import com.sensei.app.model.User;
import com.sensei.app.repository.ClassRepository;
import com.sensei.app.repository.MaterialRepository;
import com.sensei.app.repository.UserRepository;
import com.sensei.app.security.AuthenticatedUser;
import com.sensei.app.security.jwt.JwtTokenProvider;
import io.swagger.v3.core.util.Json31;
import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Documentação OpenAPI gerada pela aplicação real (perfil dev, SecurityFilterChain real).
 * Somente os repositories do MongoDB são simulados; a auto-configuração do MongoDB é excluída
 * e nenhuma chamada à OpenAI é feita.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@TestPropertySource(properties = {
        "app.jwtSecret=test-only-jwt-secret-for-automated-tests-0123456789",
        "spring.autoconfigure.exclude=" + OpenApiDocumentationTest.MONGO_AUTOCONFIG
})
class OpenApiDocumentationTest {
    static final String MONGO_AUTOCONFIG =
            "org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration,"
                    + "org.springframework.boot.autoconfigure.data.mongo.MongoRepositoriesAutoConfiguration";

    private static final Set<String> CURRENT_PATHS = Set.of(
            "/auth/login", "/auth/register",
            "/user/", "/user/me", "/user/update/{id}", "/user/delete/{id}",
            "/class/", "/class/{classId}", "/class/create", "/class/update/{classId}", "/class/delete/{classId}",
            "/material/{classId}", "/material/create", "/material/status/{materialId}/{status}",
            "/ai/transcribe", "/ai/summarize"
    );

    private static final List<String> TAGS = List.of(
            "1. Autenticação", "2. Usuários", "3. Turmas", "4. Materiais", "5. Inteligência Artificial");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ClassRepository classRepository;

    @MockitoBean
    private MaterialRepository materialRepository;

    @Autowired
    private org.springframework.beans.factory.ObjectProvider<org.flywaydb.core.Flyway> flyway;

    private String spec;

    /**
     * Proteção: contextos de teste completos nunca executam migrações (src/test/resources/config/
     * application.properties define app.flyway.enabled=false). Sem isso, este teste migraria o
     * MongoDB apontado por spring.data.mongodb.uri.
     */
    @Test
    void flywayIntegrationIsDisabledInTestContexts() {
        assertThat(flyway.getIfAvailable()).isNull();
    }

    @BeforeEach
    void loadSpecification() throws Exception {
        // Sem token: a especificação é pública quando a documentação está habilitada.
        spec = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target", "openapi.json"), spec, StandardCharsets.UTF_8);
    }

    private <T> T read(String path) {
        return JsonPath.read(spec, path);
    }

    private List<Map<String, Object>> operations() {
        Map<String, Map<String, Map<String, Object>>> paths = read("$.paths");
        List<Map<String, Object>> operations = new ArrayList<>();
        paths.forEach((path, item) -> item.forEach((method, operation) -> {
            operation.put("x-test-path", path);
            operation.put("x-test-method", method);
            operations.add(operation);
        }));
        return operations;
    }

    private String bearer(String id, String email, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName("Usuário " + id);
        user.setRole(role);
        user.setPassword("$2a$10$fakeHashForTestsOnlyNotUsedForLoginXXXXXXXXXXXXXXXXXXXX");
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        AuthenticatedUser principal = AuthenticatedUser.from(user);
        return "Bearer " + jwtTokenProvider.generateToken(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    // ---------- especificação ----------

    @Test
    void specificationIsAParseableOpenApiDocument() throws Exception {
        OpenAPI openApi = Json31.mapper().readValue(spec, OpenAPI.class);

        assertThat(openApi.getOpenapi()).startsWith("3.");
        assertThat(openApi.getPaths()).isNotEmpty();
        assertThat(openApi.getComponents().getSchemas()).containsKey("ApiErrorResponse");
    }

    @Test
    void specificationHasTitleVersionAndOrderedGroups() {
        assertThat((String) read("$.info.title")).isEqualTo("Sensei API");
        assertThat((String) read("$.info.version")).isEqualTo("1.0.0");
        assertThat((String) read("$.info.description")).contains("Authorize").contains("/auth/login");
        assertThat((List<String>) read("$.tags[*].name")).containsExactlyElementsOf(TAGS);

        operations().forEach(op -> assertThat((List<String>) op.get("tags"))
                .as(op.get("x-test-method") + " " + op.get("x-test-path"))
                .hasSize(1).allMatch(TAGS::contains));
    }

    @Test
    void bearerJwtSecuritySchemeIsDeclared() {
        Map<String, Object> scheme = read("$.components.securitySchemes.bearerAuth");

        assertThat(scheme).containsEntry("type", "http").containsEntry("scheme", "bearer").containsEntry("bearerFormat", "JWT");
    }

    @Test
    void onlyLoginAndRegisterArePublicAllOtherOperationsRequireBearer() {
        for (Map<String, Object> op : operations()) {
            String path = (String) op.get("x-test-path");
            Object security = op.get("security");

            if (path.equals("/auth/login") || path.equals("/auth/register")) {
                assertThat(security).as(path).isNull();
            } else {
                assertThat(security).as(op.get("x-test-method") + " " + path)
                        .isEqualTo(List.of(Map.of("bearerAuth", List.of())));
            }
        }
    }

    @Test
    void specificationContainsExactlyTheCurrentEndpoints() {
        Map<String, Object> paths = read("$.paths");

        assertThat(paths.keySet()).containsExactlyInAnyOrderElementsOf(CURRENT_PATHS);
        // Rotas removidas nos lotes anteriores.
        assertThat(paths).doesNotContainKeys("/user/create", "/class/update", "/error");
        assertThat((Map<String, Object>) read("$.paths['/class/update/{classId}']")).containsOnlyKeys("patch");
    }

    @Test
    void authenticatedUserIsNeverExposedAsAParameter() {
        operations().forEach(op -> {
            List<Map<String, Object>> parameters = (List<Map<String, Object>>) op.getOrDefault("parameters", List.of());
            assertThat(parameters).extracting(p -> p.get("name")).doesNotContain("currentUser");
        });
    }

    @Test
    void registerDocuments201AndLoginDocuments401() {
        assertThat((Map<String, Object>) read("$.paths['/auth/register'].post.responses"))
                .containsOnlyKeys("201", "400", "409");
        assertThat((String) read("$.paths['/auth/register'].post.responses.201.content['application/json'].schema.$ref"))
                .isEqualTo("#/components/schemas/ResponseUserDTO");
        assertThat((Map<String, Object>) read("$.paths['/auth/login'].post.responses"))
                .containsOnlyKeys("200", "400", "401");
        assertThat((String) read("$.paths['/auth/login'].post.responses.200.content['application/json'].schema.$ref"))
                .isEqualTo("#/components/schemas/JwtResponseDTO");
    }

    // ---------- esquemas ----------

    @Test
    void responseSchemasNeverExposePasswordsOrHashes() {
        Map<String, Map<String, Object>> schemas = read("$.components.schemas");

        schemas.forEach((name, schema) -> {
            Map<String, Object> properties = (Map<String, Object>) schema.getOrDefault("properties", Map.of());
            boolean isCredentialInput = name.equals("CreateUserDTO") || name.equals("LoginRequestDTO");
            if (!isCredentialInput) {
                assertThat(properties).as(name).doesNotContainKeys("password", "passwordHash", "hash");
            }
        });
        assertThat((Map<String, Object>) read("$.components.schemas.ResponseUserDTO.properties"))
                .containsOnlyKeys("id", "name", "role", "email");
        assertThat((String) read("$.components.schemas.CreateUserDTO.properties.password.format")).isEqualTo("password");
    }

    @Test
    void updateSchemasListOnlyEditableFieldsAndRejectOthers() {
        assertThat((Map<String, Object>) read("$.components.schemas.UpdateUserDTO.properties"))
                .containsOnlyKeys("name", "email");
        assertThat((Boolean) read("$.components.schemas.UpdateUserDTO.additionalProperties")).isFalse();

        assertThat((Map<String, Object>) read("$.components.schemas.UpdateClassDTO.properties"))
                .containsOnlyKeys("studentIds", "subject", "title", "description");
        assertThat((Boolean) read("$.components.schemas.UpdateClassDTO.additionalProperties")).isFalse();
    }

    @Test
    void creationSchemasDocumentRequiredFieldsEnumsAndOptionalTeacherId() {
        assertThat((List<String>) read("$.components.schemas.CreateUserDTO.required"))
                .containsExactlyInAnyOrder("name", "email", "role", "password");
        assertThat((List<String>) read("$.components.schemas.CreateUserDTO.properties.role.enum"))
                .containsExactlyInAnyOrder("TEACHER", "STUDENT");
        assertThat((Integer) read("$.components.schemas.CreateUserDTO.properties.password.minLength")).isEqualTo(8);
        assertThat((Integer) read("$.components.schemas.CreateUserDTO.properties.password.maxLength")).isEqualTo(72);

        assertThat((List<String>) read("$.components.schemas.CreateClassDTO.required"))
                .containsExactlyInAnyOrder("subject", "title", "description");
        assertThat((List<String>) read("$.components.schemas.CreateMaterialDTO.required"))
                .doesNotContain("teacherId").contains("classId", "materialType");
        assertThat((String) read("$.components.schemas.CreateMaterialDTO.properties.teacherId.description"))
                .contains("Não concede autorização");
        assertThat((List<String>) read("$.components.schemas.SummarizeRequestDTO.required"))
                .containsExactlyInAnyOrder("text", "classId");
    }

    @Test
    void classResponseDocumentsWhatStudentsDoNotReceive() {
        assertThat((String) read("$.components.schemas.ClassResponseDTO.properties.studentIds.description"))
                .contains("somente para o professor");
        assertThat((String) read("$.components.schemas.ClassResponseDTO.properties.materialIds.description"))
                .contains("somente para o professor");
    }

    @Test
    void errorSchemaMatchesApiErrorResponseAndIsUsedByEveryErrorResponse() {
        List<String> recordFields = Arrays.stream(ApiErrorResponse.class.getRecordComponents())
                .map(RecordComponent::getName).toList();

        assertThat((Map<String, Object>) read("$.components.schemas.ApiErrorResponse.properties"))
                .containsOnlyKeys(recordFields.toArray(String[]::new));
        assertThat((List<String>) read("$.components.schemas.ApiErrorResponse.required"))
                .containsExactlyInAnyOrder("status", "error", "message", "path");

        int errorResponses = 0;
        for (Map<String, Object> op : operations()) {
            Map<String, Map<String, Object>> responses = (Map<String, Map<String, Object>>) op.get("responses");
            for (var entry : responses.entrySet()) {
                if (entry.getKey().startsWith("4") || entry.getKey().startsWith("5")) {
                    errorResponses++;
                    assertThat(entry.getValue().get("content"))
                            .as(op.get("x-test-method") + " " + op.get("x-test-path") + " " + entry.getKey())
                            .isEqualTo(Map.of("application/json",
                                    Map.of("schema", Map.of("$ref", "#/components/schemas/ApiErrorResponse"))));
                }
            }
        }
        assertThat(errorResponses).isGreaterThan(30);
    }

    @Test
    void errorResponsesAreDocumentedPerOperationNotIndiscriminately() {
        assertThat((Map<String, Object>) read("$.paths['/class/'].get.responses")).containsOnlyKeys("200", "401");
        assertThat((Map<String, Object>) read("$.paths['/material/status/{materialId}/{status}'].post.responses"))
                .containsKeys("409");
        assertThat((Map<String, Object>) read("$.paths['/ai/summarize'].post.responses")).containsKeys("502");
        assertThat((Map<String, Object>) read("$.paths['/user/me'].get.responses")).doesNotContainKeys("403", "409", "502");
    }

    @Test
    void transcriptionIsAMultipartUploadOfABinaryFile() {
        Map<String, Object> content = read("$.paths['/ai/transcribe'].post.requestBody.content");

        assertThat(content).containsOnlyKeys("multipart/form-data");
        assertThat((String) read("$.paths['/ai/transcribe'].post.requestBody.content['multipart/form-data'].schema.properties.file.type"))
                .isEqualTo("string");
        assertThat((String) read("$.paths['/ai/transcribe'].post.requestBody.content['multipart/form-data'].schema.properties.file.format"))
                .isEqualTo("binary");
        assertThat((List<String>) read("$.paths['/ai/transcribe'].post.requestBody.content['multipart/form-data'].schema.required"))
                .containsExactly("file");
        assertThat((Map<String, Object>) read("$.paths['/ai/transcribe'].post.responses")).containsKeys("413", "415", "502");
    }

    @Test
    void summaryReturnsPlainText() {
        assertThat((Map<String, Object>) read("$.paths['/ai/summarize'].post.responses.200.content"))
                .containsOnlyKeys("text/plain");
    }

    // ---------- Swagger UI e segurança ----------

    @Test
    void swaggerUiIsReachableWithoutToken() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, org.hamcrest.Matchers.containsString("/swagger-ui/index.html")));
        mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk());
    }

    @Test
    void documentationDoesNotOpenProtectedEndpoints() throws Exception {
        mvc.perform(get("/class/")).andExpect(status().isUnauthorized());
        mvc.perform(get("/user/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/user/")).andExpect(status().isUnauthorized());
        mvc.perform(get("/material/any-class")).andExpect(status().isUnauthorized());
        mvc.perform(post("/ai/summarize").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        // Escrita nos caminhos da documentação não é liberada (somente GET).
        mvc.perform(post("/v3/api-docs")).andExpect(status().isUnauthorized());
    }

    @Test
    void registerAndLoginRemainPublicInTheFullApplication() throws Exception {
        when(userRepository.findByEmail("nova@test.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User saved = inv.getArgument(0);
            saved.setId("new-user");
            return saved;
        });

        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Nova","email":"nova@test.com","role":"TEACHER","password":"senhaSegura123"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ninguem@test.com\",\"password\":\"senhaErrada1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    void authorizationRulesStillApplyInTheFullApplication() throws Exception {
        String student = bearer("s1", "aluno@test.com", UserRole.STUDENT);

        mvc.perform(post("/class/create").header(HttpHeaders.AUTHORIZATION, student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"F\",\"title\":\"T\",\"description\":\"D\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mvc.perform(get("/user/").header(HttpHeaders.AUTHORIZATION, student))
                .andExpect(status().isForbidden());
        mvc.perform(get("/user/me").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-valid-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void transcriptionRejectsNonMultipartRequestsWithoutCallingOpenAi() throws Exception {
        String teacher = bearer("t1", "prof@test.com", UserRole.TEACHER);

        mvc.perform(post("/ai/transcribe").header(HttpHeaders.AUTHORIZATION, teacher)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));

        mvc.perform(multipart("/ai/transcribe")
                        .file(new MockMultipartFile("other", "x.txt", "text/plain", new byte[]{1}))
                        .header(HttpHeaders.AUTHORIZATION, teacher))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Required part 'file' is missing."));
    }
}
