package com.sensei.app.controller;

import com.sensei.app.config.ApiDocs;
import com.sensei.app.dtos.ClassResponseDTO;
import com.sensei.app.dtos.CreateClassDTO;
import com.sensei.app.dtos.UpdateClassDTO;
import com.sensei.app.security.AuthenticatedUser;
import com.sensei.app.service.ClassService;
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
@RequestMapping("/class")
@Tag(name = ApiDocs.TAG_CLASSES)
@SecurityRequirement(name = ApiDocs.BEARER_AUTH)
public class ClassController {
    private static final String CLASS_ID = "ID da turma.";
    private static final String NOT_FOUND = "Turma inexistente ou pertencente a outro professor (respostas idênticas).";

    private final ClassService classService;

    public ClassController(ClassService classService) {
        this.classService = classService;
    }

    /**
     * Professor: suas turmas. Aluno: turmas em que está matriculado.
     */
    @GetMapping("/")
    @Operation(
            summary = "Listar minhas turmas",
            description = "Professor: turmas sob sua responsabilidade, com `studentIds` e `materialIds`. "
                    + "Aluno: turmas em que está matriculado, **sem** `studentIds` e `materialIds`. "
                    + "Usuário sem papel recebe lista vazia."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Turmas visíveis ao usuário."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado.")
    })
    public ResponseEntity<List<ClassResponseDTO>> index(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(this.classService.index(currentUser));
    }

    /**
     * Turma do professor responsável ou de um aluno matriculado; 404 nos demais casos.
     */
    @GetMapping("/{classId}")
    @Operation(
            summary = "Consultar turma",
            description = "Professor responsável (visão completa) ou aluno matriculado (sem `studentIds` e `materialIds`). "
                    + "Turmas de terceiros respondem 404, exatamente como turmas inexistentes."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Turma encontrada."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "404", description = "Turma inexistente ou sem vínculo com o usuário.")
    })
    public ResponseEntity<ClassResponseDTO> getClassById(
            @Parameter(description = CLASS_ID) @PathVariable("classId") String classId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(this.classService.getClassView(classId, currentUser));
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(
            summary = "Criar turma",
            description = "Somente `TEACHER`. O professor responsável é sempre o usuário autenticado. `studentIds` "
                    + "deve conter apenas IDs de alunos cadastrados (duplicados são removidos)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Turma criada (visão do professor)."),
            @ApiResponse(responseCode = "400", description = "Campos obrigatórios ausentes (ver `fieldErrors`) ou "
                    + "`studentIds` com IDs que não são de alunos cadastrados."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "Usuário não é professor, ou `teacherId` informado é de outro professor.")
    })
    public ResponseEntity<ClassResponseDTO> createClass(
            @Valid @RequestBody CreateClassDTO classDTO,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(this.classService.createClass(classDTO, currentUser));
    }

    @PatchMapping("/update/{classId}")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(
            summary = "Atualizar turma",
            description = "Somente o professor responsável. Atualização parcial de `subject`, `title`, `description` e "
                    + "`studentIds` (quando informado, substitui as matrículas). O professor responsável e os materiais "
                    + "vinculados não podem ser alterados: `teacherId`, `materialIds` ou qualquer outro campo é rejeitado com 400."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Turma atualizada (visão do professor)."),
            @ApiResponse(responseCode = "400", description = "Nenhum campo informado, campo não permitido ou matrícula inválida."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "Usuário não é professor."),
            @ApiResponse(responseCode = "404", description = NOT_FOUND)
    })
    public ResponseEntity<ClassResponseDTO> updateClass(
            @Parameter(description = CLASS_ID) @PathVariable("classId") String classId,
            @Valid @RequestBody UpdateClassDTO classDTO,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(this.classService.updateClass(classId, classDTO, currentUser));
    }

    @DeleteMapping("/delete/{classId}")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(
            summary = "Excluir turma",
            description = "Somente o professor responsável. Turmas com materiais não são excluídas (sem exclusão em cascata)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Turma excluída (sem corpo)."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "Usuário não é professor."),
            @ApiResponse(responseCode = "404", description = NOT_FOUND),
            @ApiResponse(responseCode = "409", description = "A turma possui materiais.")
    })
    public void deleteClass(
            @Parameter(description = CLASS_ID) @PathVariable("classId") String classId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        this.classService.deleteClass(classId, currentUser);
    }
}
