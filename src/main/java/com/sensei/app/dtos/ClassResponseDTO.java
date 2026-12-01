package com.sensei.app.dtos;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.sensei.app.model.Class;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Representação de turma na API.
 * - Professor responsável: todos os campos, incluindo matrículas (studentIds) e materialIds.
 * - Aluno matriculado: somente dados descritivos; studentIds e materialIds são omitidos
 *   (não expõe colegas nem referências a materiais pendentes).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Turma. O professor responsável recebe todos os campos; alunos matriculados não recebem "
        + "studentIds nem materialIds.")
public record ClassResponseDTO(
        @Schema(description = "ID da turma.", example = "665f1c2a9b1e8a3d4c5b6a80")
        String id,
        @Schema(description = "ID do professor responsável.", example = "665f1c2a9b1e8a3d4c5b6a70")
        String teacherId,
        @Schema(description = "IDs dos alunos matriculados. Presente somente para o professor responsável.")
        List<String> studentIds,
        @Schema(description = "IDs dos materiais da turma (inclusive pendentes). Presente somente para o professor responsável.")
        List<String> materialIds,
        @Schema(description = "Disciplina.", example = "Matemática")
        String subject,
        @Schema(description = "Título.", example = "Matemática - 7º ano A")
        String title,
        @Schema(description = "Descrição.", example = "Turma da manhã")
        String description
) {
    public static ClassResponseDTO forTeacher(Class clazz) {
        return new ClassResponseDTO(
                clazz.getId(),
                clazz.getTeacherId(),
                copyOf(clazz.getStudentIds()),
                copyOf(clazz.getMaterialIds()),
                clazz.getSubject(),
                clazz.getTitle(),
                clazz.getDescription()
        );
    }

    public static ClassResponseDTO forStudent(Class clazz) {
        return new ClassResponseDTO(
                clazz.getId(),
                clazz.getTeacherId(),
                null,
                null,
                clazz.getSubject(),
                clazz.getTitle(),
                clazz.getDescription()
        );
    }

    private static List<String> copyOf(List<String> values) {
        return values == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(values));
    }
}
