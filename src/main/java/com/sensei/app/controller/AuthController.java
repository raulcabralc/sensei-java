package com.sensei.app.controller;

import com.sensei.app.config.ApiDocs;
import com.sensei.app.dtos.CreateUserDTO;
import com.sensei.app.dtos.JwtResponseDTO;
import com.sensei.app.dtos.LoginRequestDTO;
import com.sensei.app.dtos.ResponseUserDTO;
import com.sensei.app.service.AuthService;
import com.sensei.app.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = ApiDocs.TAG_AUTH)
public class AuthController {
    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    @PostMapping("/login")
    @Operation(
            summary = "Fazer login",
            description = "Público. Valida e-mail e senha e retorna um JWT do tipo Bearer (validade padrão: 24 h). "
                    + "Use o valor de `token` no botão **Authorize**. E-mail inexistente e senha incorreta "
                    + "recebem exatamente a mesma resposta 401."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credenciais válidas; JWT emitido."),
            @ApiResponse(responseCode = "400", description = "E-mail ou senha ausentes (ver `fieldErrors`)."),
            @ApiResponse(responseCode = "401", description = "E-mail ou senha inválidos (mensagem genérica).")
    })
    public ResponseEntity<JwtResponseDTO> login(@Valid @RequestBody LoginRequestDTO loginRequestDTO) {
        return this.authService.login(loginRequestDTO.getEmail(), loginRequestDTO.getPassword());
    }

    /**
     * Cadastro público de professores e alunos. Único fluxo de criação de contas.
     */
    @PostMapping("/register")
    @Operation(
            summary = "Cadastrar usuário",
            description = "Público. Cria uma conta de professor (`TEACHER`) ou aluno (`STUDENT`). O papel só pode ser "
                    + "escolhido aqui e não pode ser alterado depois. A senha (8 a 72 caracteres, no máximo 72 bytes) "
                    + "é armazenada com BCrypt; a resposta nunca inclui senha ou hash. O e-mail deve ser único."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Conta criada.",
                    content = @Content(schema = @Schema(implementation = ResponseUserDTO.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos (ver `fieldErrors`), papel fora de "
                    + "TEACHER/STUDENT ou senha acima de 72 bytes."),
            @ApiResponse(responseCode = "409", description = "E-mail já cadastrado.")
    })
    public ResponseEntity<ResponseUserDTO> register(@Valid @RequestBody CreateUserDTO userDTO) {
        return ResponseEntity.status(HttpStatus.CREATED).body(this.userService.createUser(userDTO));
    }
}
