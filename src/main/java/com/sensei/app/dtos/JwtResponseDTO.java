package com.sensei.app.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "JWT emitido no login. Envie-o como `Authorization: Bearer <token>`.")
public class JwtResponseDTO {
    public JwtResponseDTO(String jwt) {
        token = jwt;
    }

    @Schema(description = "JWT assinado (HMAC-SHA). Use-o no botão Authorize.", example = "eyJhbGciOi...")
    private String token;
    @Schema(description = "Tipo do token.", example = "Bearer")
    private String type = "Bearer";
}
