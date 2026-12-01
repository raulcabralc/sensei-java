package com.sensei.app.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Credenciais de login.")
public class LoginRequestDTO {
    @Schema(description = "E-mail cadastrado.", example = "professora@escola.edu.br")
    @NotBlank
    private String email;

    @Schema(description = "Senha da conta.", example = "senhaSegura123", format = "password")
    @NotBlank
    private String password;
}
