package com.sensei.app.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(description = "Exercício de múltipla escolha.")
public class TaskDTO {
    private String taskTitle;

    private String taskDescription;

    private List<TaskOptionDTO> taskOptions;

    @Schema(description = "ID da opção correta (corresponde a taskOptions[].id). Também é retornado aos alunos nos materiais aprovados.")
    private int correctOption;
}
