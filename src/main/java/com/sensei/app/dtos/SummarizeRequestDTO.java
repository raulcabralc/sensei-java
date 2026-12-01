package com.sensei.app.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Texto da aula a resumir. Somente o campo text é enviado à OpenAI.")
public class SummarizeRequestDTO {
    @Schema(description = "Texto (por exemplo, a transcrição da aula) a ser resumido.", example = "Hoje estudamos frações e números decimais...")
    @NotBlank(message = "Text was not provided. Use 'text' to type the text.")
    private String text;

    @Schema(description = "ID de uma turma do professor autenticado; o resumo é salvo nela como material WAITING.", example = "665f1c2a9b1e8a3d4c5b6a80")
    @NotBlank(message = "ClassId was not provided. Use 'classId' to type the text.")
    private String classId;

    /**
     * Opcional. O material gerado é sempre atribuído ao professor autenticado; se informado,
     * deve ser igual ao ID dele (mantido por compatibilidade com clientes existentes).
     */
    @Schema(description = "Opcional, mantido por compatibilidade. Não concede autorização: se informado, deve ser o ID do próprio professor autenticado (caso contrário, 403).")
    private String teacherId;
}