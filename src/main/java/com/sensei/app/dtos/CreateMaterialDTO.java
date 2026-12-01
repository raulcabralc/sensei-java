package com.sensei.app.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import com.sensei.app.enums.MaterialType;
import com.sensei.app.model.Material;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Dados de criação de material. O material é criado com status WAITING.")
public class CreateMaterialDTO {
    @Schema(description = "ID de uma turma do professor autenticado.", example = "665f1c2a9b1e8a3d4c5b6a80")
    @NotNull(message = "ClassId is required.")
    private String classId;

    /**
     * Opcional. O autor é sempre o professor autenticado; se informado,
     * deve ser igual ao ID dele (mantido por compatibilidade com clientes existentes).
     */
    @Schema(description = "Opcional, mantido por compatibilidade. Não concede autorização: se informado, deve ser o ID do próprio professor autenticado (caso contrário, 403).")
    private String teacherId;

    @Schema(description = "BASIC (texto) ou TASKS (lista de exercícios).", example = "BASIC")
    @NotNull(message = "MaterialType is required.")
    private MaterialType materialType;

    @Schema(description = "Título do material.", example = "Frações - resumo")
    @NotNull(message = "Title is required.")
    private String title;

    @Schema(description = "Descrição do material.", example = "Resumo da aula de frações")
    @NotNull(message = "Description is required.")
    private String description;

    @Schema(description = "Obrigatório quando materialType = BASIC; ignorado em TASKS.", example = "Uma fração representa partes de um todo...")
    private String text;

    @Schema(description = "Obrigatório (não vazio) quando materialType = TASKS; ignorado em BASIC.")
    private List<TaskDTO> tasks;

    public Material toEntity() {
        Material material = new Material();

        material.setClassId(this.classId);
        material.setTeacherId(this.teacherId);
        material.setMaterialType(this.materialType);
        material.setTitle(this.title);
        material.setDescription(this.description);
        material.setText(this.text);
        material.setTasks(this.tasks);

        return material;
    }
}
