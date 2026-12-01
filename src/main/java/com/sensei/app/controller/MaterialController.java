package com.sensei.app.controller;

import com.sensei.app.config.ApiDocs;
import com.sensei.app.dtos.CreateMaterialDTO;
import com.sensei.app.dtos.MaterialResponseDTO;
import com.sensei.app.enums.MaterialStatus;
import com.sensei.app.security.AuthenticatedUser;
import com.sensei.app.service.MaterialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/material")
@Tag(name = ApiDocs.TAG_MATERIALS)
@SecurityRequirement(name = ApiDocs.BEARER_AUTH)
public class MaterialController {
    private final MaterialService materialService;

    public MaterialController(MaterialService materialService) {
        this.materialService = materialService;
    }

    /**
     * Professor responsável: todos os materiais da turma. Aluno matriculado: somente APPROVED.
     */
    @GetMapping("/{classId}")
    @Operation(
            summary = "Listar materiais de uma turma",
            description = "Professor responsável: todos os materiais (`WAITING` e `APPROVED`). Aluno matriculado: "
                    + "somente materiais `APPROVED`; pendentes nunca são retornados. Turmas sem vínculo com o usuário "
                    + "respondem 404, como turmas inexistentes."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Materiais visíveis ao usuário."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "404", description = "Turma inexistente ou sem vínculo com o usuário.")
    })
    public ResponseEntity<List<MaterialResponseDTO>> index(
            @Parameter(description = "ID da turma.") @PathVariable("classId") String classId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(this.materialService.index(classId, currentUser));
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(
            summary = "Criar material",
            description = "Somente o professor responsável pela turma. O material é criado com status `WAITING` "
                    + "(invisível aos alunos até a aprovação) e tem como autor o professor autenticado. "
                    + "`BASIC` exige `text`; `TASKS` exige `tasks`."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Material criado com status WAITING."),
            @ApiResponse(responseCode = "400", description = "Campos obrigatórios ausentes (ver `fieldErrors`) ou "
                    + "conteúdo incompatível com o `materialType`."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "Usuário não é professor, ou `teacherId` informado é de outro professor."),
            @ApiResponse(responseCode = "404", description = "Turma inexistente ou pertencente a outro professor.")
    })
    public ResponseEntity<MaterialResponseDTO> createMaterial(
            @Valid @RequestBody CreateMaterialDTO materialDTO,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(this.materialService.createMaterial(materialDTO, currentUser));
    }

    @PostMapping("/status/{materialId}/{status}")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(
            summary = "Aprovar material",
            description = "Somente o professor responsável pela turma do material. A única transição permitida é "
                    + "`WAITING` → `APPROVED`; qualquer outra responde 409."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Material aprovado."),
            @ApiResponse(responseCode = "400", description = "Valor de `status` fora de WAITING/APPROVED."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "Usuário não é professor."),
            @ApiResponse(responseCode = "404", description = "Material inexistente ou de turma de outro professor (respostas idênticas)."),
            @ApiResponse(responseCode = "409", description = "Transição de status inválida (ex.: material já aprovado).")
    })
    public ResponseEntity<MaterialResponseDTO> changeStatus(
            @Parameter(description = "ID do material.") @PathVariable("materialId") String materialId,
            @Parameter(description = "Novo status. Única transição aceita: WAITING → APPROVED.")
            @PathVariable("status") MaterialStatus status,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(this.materialService.changeStatus(materialId, status, currentUser));
    }
}
