package com.sensei.app.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import com.sensei.app.enums.MaterialStatus;
import com.sensei.app.enums.MaterialType;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(description = "Material de estudo. Alunos só recebem materiais APPROVED.")
public class MaterialResponseDTO {
    private String id;

    private String classId;

    @Schema(description = "ID do professor autor.")
    private String teacherId;

    private MaterialType materialType;

    private String title;

    private String description;

    @Schema(description = "Conteúdo (materiais BASIC); null em TASKS.")
    private String text;

    @Schema(description = "Exercícios (materiais TASKS); null em BASIC.")
    private List<TaskDTO> tasks;

    @Schema(description = "WAITING (aguardando aprovação do professor) ou APPROVED (visível aos alunos).")
    private MaterialStatus status;
}
