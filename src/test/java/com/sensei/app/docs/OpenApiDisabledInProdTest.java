package com.sensei.app.docs;

import com.sensei.app.repository.ClassRepository;
import com.sensei.app.repository.MaterialRepository;
import com.sensei.app.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Perfil prod sem configuração explícita: a documentação não é gerada nem exposta, e as rotas
 * da documentação seguem a regra geral de autenticação.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@TestPropertySource(properties = {
        "app.jwtSecret=test-only-jwt-secret-for-automated-tests-0123456789",
        "openai.api.key=test-only-key-not-a-real-credential",
        "spring.autoconfigure.exclude=" + OpenApiDocumentationTest.MONGO_AUTOCONFIG
})
class OpenApiDisabledInProdTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private Environment environment;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ClassRepository classRepository;

    @MockitoBean
    private MaterialRepository materialRepository;

    @Test
    void documentationIsDisabledByDefaultInProd() {
        assertThat(environment.getProperty("springdoc.api-docs.enabled", Boolean.class)).isFalse();
        assertThat(environment.getProperty("springdoc.swagger-ui.enabled", Boolean.class)).isFalse();
    }

    @Test
    void documentationRoutesAreNotPublicInProd() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().isUnauthorized());
    }

    @Test
    void apiBehaviourIsUnchangedWithDocumentationDisabled() throws Exception {
        mvc.perform(get("/class/")).andExpect(status().isUnauthorized());
    }
}
