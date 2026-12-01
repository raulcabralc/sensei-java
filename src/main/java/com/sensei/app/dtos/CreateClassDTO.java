package com.sensei.app.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import com.sensei.app.model.Class;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "Dados de criação de turma. O professor responsável é o usuário autenticado.")
public class CreateClassDTO {
    /**
     * Opcional. O professor responsável é sempre o usuário autenticado; se informado,
     * deve ser igual ao ID dele (mantido por compatibilidade com clientes existentes).
     */
    @Schema(description = "Opcional, mantido por compatibilidade. Não concede autorização: se informado, deve ser o ID do próprio professor autenticado (caso contrário, 403).", example = "665f1c2a9b1e8a3d4c5b6a70")
    private String teacherId;

    @Schema(description = "Opcional. IDs de alunos cadastrados (papel STUDENT) a matricular; duplicados são removidos.")
    private List<String> studentIds;

    @Schema(description = "Disciplina.", example = "Matemática")
    @NotNull
    private String subject;

    @Schema(description = "Título da turma.", example = "Matemática - 7º ano A")
    @NotNull
    private String title;

    @Schema(description = "Descrição da turma.", example = "Turma da manhã")
    @NotNull
    private String description;

    public Class toEntity(String ownerTeacherId, List<String> validatedStudentIds) {
        Class newClass = new Class();

        newClass.setTeacherId(ownerTeacherId);
        newClass.setStudentIds(new ArrayList<>(validatedStudentIds));
        newClass.setMaterialIds(new ArrayList<>());
        newClass.setSubject(subject);
        newClass.setTitle(title);
        newClass.setDescription(description);

        return newClass;
    }
}
