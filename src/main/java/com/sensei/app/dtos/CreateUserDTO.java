package com.sensei.app.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import com.sensei.app.enums.UserRole;
import com.sensei.app.model.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Dados de cadastro. O papel só pode ser escolhido aqui.")
public class CreateUserDTO {
    @Schema(description = "Nome do usuário.", example = "Ana Souza")
    @NotBlank(message = "Name is required.")
    private String name;

    @Schema(description = "E-mail único.", example = "professora@escola.edu.br")
    @NotBlank(message = "Email is required.")
    @Email(message = "Invalid email.")
    private String email;

    @Schema(description = "Papel da conta: TEACHER (professor) ou STUDENT (aluno). Não pode ser alterado depois.", example = "TEACHER")
    @NotNull(message = "Role is required.")
    private UserRole role;

    // BCrypt processa no máximo 72 bytes; o UserService também valida o tamanho em bytes.
    @Schema(description = "Senha de 8 a 72 caracteres (no máximo 72 bytes em UTF-8). Armazenada com BCrypt e nunca retornada.", example = "senhaSegura123", format = "password")
    @NotBlank(message = "Password is required.")
    @Size(min = 8, max = 72, message = "Password must have between 8 and 72 characters.")
    private String password;

    public User toEntity() {
        User user = new User();

        user.setName(this.name);
        user.setEmail(this.email);
        user.setRole(this.role);
        user.setPassword(this.password);

        return user;
    }
}
