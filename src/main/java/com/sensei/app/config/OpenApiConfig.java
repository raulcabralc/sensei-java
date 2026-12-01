package com.sensei.app.config;

import com.sensei.app.dtos.ApiErrorResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

/**
 * Documentação OpenAPI da Sensei API (springdoc).
 * Os grupos (tags) aparecem na ordem declarada; as operações protegidas usam o esquema bearerAuth.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Sensei API",
                version = "1.0.0",
                description = """
                        Backend do **Sensei**, copiloto para professores: turmas, materiais de estudo com \
                        aprovação do professor e geração de resumos/transcrições com IA (OpenAI).

                        **Autenticação**
                        1. Cadastre-se em `POST /auth/register` (papel `TEACHER` ou `STUDENT`).
                        2. Faça login em `POST /auth/login` e copie o valor de `token`.
                        3. Clique em **Authorize** e cole somente o token (o prefixo `Bearer` é adicionado \
                        automaticamente).

                        Acessar esta documentação não exige token; executar as operações protegidas (cadeado) \
                        exige um JWT válido e respeita as mesmas regras de autorização da API.

                        **Papéis**
                        - `TEACHER`: gerencia as próprias turmas e materiais, aprova materiais e usa a IA.
                        - `STUDENT`: consulta as turmas em que está matriculado e os materiais aprovados delas.

                        **Erros** seguem sempre o formato `ApiErrorResponse` (`status`, `error`, `message`, `path`; \
                        validações incluem `fieldErrors`). Recursos de outros usuários respondem **404**, \
                        exatamente como recursos inexistentes, para não revelar sua existência."""
        ),
        tags = {
                @Tag(name = ApiDocs.TAG_AUTH, description = "Cadastro público e login (emissão do JWT)."),
                @Tag(name = ApiDocs.TAG_USERS, description = "Perfil e conta do usuário autenticado."),
                @Tag(name = ApiDocs.TAG_CLASSES, description = "Turmas: gerenciadas pelo professor responsável, consultadas pelos alunos matriculados."),
                @Tag(name = ApiDocs.TAG_MATERIALS, description = "Materiais de estudo: criados como WAITING e visíveis aos alunos após aprovação."),
                @Tag(name = ApiDocs.TAG_AI, description = "Transcrição e resumo com OpenAI (somente professores).")
        }
)
@SecurityScheme(
        name = ApiDocs.BEARER_AUTH,
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "JWT retornado por POST /auth/login. Informe apenas o token; o Swagger UI envia `Authorization: Bearer <token>`."
)
public class OpenApiConfig {
    private static final String ERROR_SCHEMA = "ApiErrorResponse";

    /**
     * Registra ApiErrorResponse como componente e o usa como corpo de toda resposta 4xx/5xx.
     * Sem isso, o springdoc preencheria as respostas de erro com o tipo de retorno do método
     * (ex.: um 404 documentado como ClassResponseDTO). Todos os erros da API usam ApiErrorResponse.
     */
    @Bean
    public OpenApiCustomizer errorResponseCustomizer() {
        return openApi -> {
            Map<String, Schema> errorSchemas = ModelConverters.getInstance().read(ApiErrorResponse.class);
            errorSchemas.forEach(openApi.getComponents()::addSchemas);

            Content errorContent = new Content().addMediaType(
                    org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + ERROR_SCHEMA)));

            if (openApi.getPaths() == null) {
                return;
            }

            openApi.getPaths().values().forEach(pathItem -> pathItem.readOperations().forEach(operation -> {
                if (operation.getResponses() == null) {
                    return;
                }

                operation.getResponses().forEach((code, response) -> {
                    if (isError(code)) {
                        response.setContent(errorContent);
                    }
                });
            }));
        };
    }

    private static boolean isError(String code) {
        return code.length() == 3 && (code.startsWith("4") || code.startsWith("5"));
    }
}
