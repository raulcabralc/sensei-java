package com.sensei.app.docs;

import com.sensei.app.repository.ClassRepository;
import com.sensei.app.repository.MaterialRepository;
import com.sensei.app.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Em prod, a documentação só é exposta com habilitação explícita (API_DOCS_ENABLED=true),
 * e mesmo assim os endpoints da API continuam protegidos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@TestPropertySource(properties = {
        "API_DOCS_ENABLED=true",
        "app.jwtSecret=test-only-jwt-secret-for-automated-tests-0123456789",
        "openai.api.key=test-only-key-not-a-real-credential",
        "spring.autoconfigure.exclude=" + OpenApiDocumentationTest.MONGO_AUTOCONFIG
})
class OpenApiExplicitlyEnabledInProdTest {
    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private ClassRepository classRepository;

    @MockitoBean
    private MaterialRepository materialRepository;

    @Test
    void documentationCanBeEnabledExplicitly() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void protectedEndpointsStillRequireAuthentication() throws Exception {
        mvc.perform(get("/class/")).andExpect(status().isUnauthorized());
        mvc.perform(get("/user/me")).andExpect(status().isUnauthorized());
    }
}
