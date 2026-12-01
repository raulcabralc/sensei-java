package com.sensei.app.dtos;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Campos atualizáveis de uma turma: subject, title, description e studentIds (matrículas).
 * Campos ausentes (null) não são alterados. teacherId, materialIds, id e qualquer outro
 * campo são registrados em {@link #getUnsupportedFields()} e a atualização é rejeitada.
 */
@Data
@NoArgsConstructor
@Schema(
        description = "Atualização parcial de turma. Somente subject, title, description e studentIds são aceitos; "
                + "teacherId, materialIds ou qualquer outro campo é rejeitado com 400. Informe ao menos um campo.",
        additionalProperties = Schema.AdditionalPropertiesValue.FALSE
)
public class UpdateClassDTO {
    @Schema(description = "Opcional. Quando informado, substitui as matrículas: apenas IDs de alunos cadastrados "
            + "(duplicados são removidos; lista vazia remove todos os alunos).")
    private List<String> studentIds;

    @Schema(description = "Nova disciplina (opcional).", example = "Matemática")
    private String subject;

    @Schema(description = "Novo título (opcional).", example = "Matemática - 7º ano B")
    private String title;

    @Schema(description = "Nova descrição (opcional).", example = "Turma da tarde")
    private String description;

    @JsonIgnore
    private final Set<String> unsupportedFields = new LinkedHashSet<>();

    @JsonAnySetter
    public void registerUnsupportedField(String field, Object ignoredValue) {
        this.unsupportedFields.add(field);
    }

    public Set<String> getUnsupportedFields() {
        return Collections.unmodifiableSet(unsupportedFields);
    }
}
