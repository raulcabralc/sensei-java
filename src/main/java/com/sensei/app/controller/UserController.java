package com.sensei.app.controller;

import com.sensei.app.config.ApiDocs;
import com.sensei.app.dtos.ResponseUserDTO;
import com.sensei.app.dtos.UpdateUserDTO;
import com.sensei.app.exceptions.EmailAlreadyExistsException;
import com.sensei.app.security.AuthenticatedUser;
import com.sensei.app.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/user")
@Tag(name = ApiDocs.TAG_USERS)
@SecurityRequirement(name = ApiDocs.BEARER_AUTH)
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Lista de usuários (sem dados sensíveis). Restrita a professores,
     * que precisam dos IDs de alunos para montar turmas.
     */
    @GetMapping("/")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(
            summary = "Listar usuários",
            description = "Somente `TEACHER`. Lista os usuários cadastrados (sem senha ou hash), para que o professor "
                    + "obtenha os IDs de alunos usados nas matrículas."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de usuários."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "Usuário autenticado não é professor.")
    })
    public List<ResponseUserDTO> home() {
        return this.userService.index();
    }

    /**
     * Dados do próprio usuário autenticado, incluindo o ID persistido.
     */
    @GetMapping("/me")
    @Operation(
            summary = "Consultar o próprio perfil",
            description = "Qualquer usuário autenticado. Retorna os dados da conta do token, incluindo o `id` usado em "
                    + "`PATCH /user/update/{id}` e `DELETE /user/delete/{id}`. Nunca retorna senha."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dados do usuário autenticado."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado.")
    })
    public ResponseUserDTO me(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return this.userService.getUser(currentUser.getId());
    }

    @PatchMapping("/update/{id}")
    @Operation(
            summary = "Atualizar a própria conta",
            description = "Qualquer usuário autenticado, somente na própria conta. Atualização parcial: apenas `name` e "
                    + "`email` são aceitos. O papel (`role`) não pode ser alterado e qualquer outro campo "
                    + "(`role`, `id`, `password`...) é rejeitado com 400. Alterar o e-mail invalida o token atual, pois "
                    + "o JWT identifica o usuário pelo e-mail: faça login novamente."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conta atualizada."),
            @ApiResponse(responseCode = "400", description = "E-mail inválido, nenhum campo informado ou campo não permitido."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "O `id` não é o do usuário autenticado (mesma resposta "
                    + "para contas existentes ou não)."),
            @ApiResponse(responseCode = "404", description = "A própria conta não existe mais."),
            @ApiResponse(responseCode = "409", description = "O novo e-mail já está em uso.")
    })
    public ResponseUserDTO updateUser(
            @Parameter(description = "ID do próprio usuário (obtido em GET /user/me).") @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateUserDTO userDTO
    ) throws EmailAlreadyExistsException {
        return this.userService.updateUser(id, currentUser.getId(), userDTO);
    }

    @DeleteMapping("/delete/{id}")
    @Operation(
            summary = "Excluir a própria conta",
            description = "Qualquer usuário autenticado, somente na própria conta. Não há exclusão em cascata: contas "
                    + "referenciadas por turmas (como professor ou aluno matriculado) ou por materiais não são excluídas."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conta excluída (sem corpo)."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "O `id` não é o do usuário autenticado."),
            @ApiResponse(responseCode = "404", description = "A própria conta não existe mais."),
            @ApiResponse(responseCode = "409", description = "A conta é referenciada por turmas ou materiais.")
    })
    public void deleteUser(
            @Parameter(description = "ID do próprio usuário (obtido em GET /user/me).") @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        this.userService.deleteUser(id, currentUser.getId());
    }
}
