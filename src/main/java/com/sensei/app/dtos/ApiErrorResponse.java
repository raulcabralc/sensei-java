package com.sensei.app.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;

import java.util.Map;

/**
 * Formato único das respostas de erro da API (segurança e negócio):
 * {"status": 404, "error": "Not Found", "message": "...", "path": "/..."}
 * Erros de validação incluem também "fieldErrors": {"campo": "mensagem"}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Formato único de erro da API.")
public record ApiErrorResponse(
        @Schema(description = "Código HTTP.", example = "404", requiredMode = Schema.RequiredMode.REQUIRED)
        int status,
        @Schema(description = "Descrição padrão do código HTTP.", example = "Not Found", requiredMode = Schema.RequiredMode.REQUIRED)
        String error,
        @Schema(description = "Mensagem legível, sem detalhes internos.", example = "Class not found.", requiredMode = Schema.RequiredMode.REQUIRED)
        String message,
        @Schema(description = "Caminho da requisição.", example = "/class/665f1c2a9b1e8a3d4c5b6a80", requiredMode = Schema.RequiredMode.REQUIRED)
        String path,
        @Schema(description = "Somente em erros de validação (400): campo → mensagem.", example = "{\"title\": \"must not be null\"}")
        Map<String, String> fieldErrors
) {
    public static ApiErrorResponse of(HttpStatus status, String message, String path) {
        return new ApiErrorResponse(status.value(), status.getReasonPhrase(), message, path, null);
    }

    public static ApiErrorResponse withFieldErrors(HttpStatus status, String message, String path,
                                                   Map<String, String> fieldErrors) {
        return new ApiErrorResponse(status.value(), status.getReasonPhrase(), message, path, fieldErrors);
    }
}
