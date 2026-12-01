package com.sensei.app.dtos;

import com.sensei.app.enums.UserRole;
import com.sensei.app.model.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Representação pública de um usuário. Nunca inclui senha ou hash.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Dados públicos de um usuário (nunca inclui senha ou hash).")
public class ResponseUserDTO {
    @Schema(description = "ID do usuário.", example = "665f1c2a9b1e8a3d4c5b6a70")
    private String id;

    @Schema(description = "Nome.", example = "Ana Souza")
    private String name;

    @Schema(description = "Papel definido no cadastro.", example = "TEACHER")
    private UserRole role;

    @Schema(description = "E-mail.", example = "professora@escola.edu.br")
    private String email;

    public static ResponseUserDTO from(User user) {
        return new ResponseUserDTO(user.getId(), user.getName(), user.getRole(), user.getEmail());
    }
}
